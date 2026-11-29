package com.pleysje.service;

import com.pleysje.config.ArsenalProperties;
import com.pleysje.domain.AppSettings;
import com.pleysje.domain.Enums.ListingCategory;
import com.pleysje.domain.Enums.ListingStatus;
import com.pleysje.domain.Listing;
import com.pleysje.domain.Message;
import com.pleysje.domain.User;
import com.pleysje.domain.Wish;
import com.pleysje.repo.AttachmentRepository;
import com.pleysje.repo.ListingRepository;
import com.pleysje.repo.MessageRepository;
import com.pleysje.repo.UserRepository;
import com.pleysje.repo.WeaponRepository;
import com.pleysje.repo.WishRepository;
import com.pleysje.web.ApiException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Noticeboard between the users of one installation: listings, messages and a wishlist.
 * Sellers are shown by first name and initial only; contact happens through messages.
 */
@Service
public class BoardService {

    private final ListingRepository listings;
    private final MessageRepository messages;
    private final WishRepository wishes;
    private final UserRepository users;
    private final WeaponRepository weapons;
    private final AttachmentRepository attachments;
    private final SettingsService settings;
    private final MailService mail;
    private final ArsenalProperties props;

    public BoardService(ListingRepository listings, MessageRepository messages, WishRepository wishes, UserRepository users,
                        WeaponRepository weapons, AttachmentRepository attachments, SettingsService settings,
                        MailService mail, ArsenalProperties props) {
        this.listings = listings;
        this.messages = messages;
        this.wishes = wishes;
        this.users = users;
        this.weapons = weapons;
        this.attachments = attachments;
        this.settings = settings;
        this.mail = mail;
        this.props = props;
    }

    public record ListingDto(Long id, ListingCategory category, String title, String description, String calibre,
                             BigDecimal price, boolean permitRequired, String location, ListingStatus status, Long weaponId,
                             String seller, Long sellerId, boolean mine, Long photoId, Instant createdAt) {
    }

    public record ListingInput(ListingCategory category, String title, String description, String calibre, BigDecimal price,
                               String location, Long weaponId, ListingStatus status) {
    }

    AppSettings requireBoard() {
        AppSettings s = settings.get();
        if (!s.noticeboardEnabled) {
            throw new ApiException(HttpStatus.FORBIDDEN, "noticeboard_off");
        }
        return s;
    }

    /** Items that need a licence: weapons and licence-bound parts. */
    static boolean needsPermit(ListingCategory c) {
        return c == ListingCategory.WEAPON || c == ListingCategory.PART_PERMIT;
    }

    // ---------------- listings ----------------

    @Transactional(readOnly = true)
    public List<ListingDto> board(Long me) {
        requireBoard();
        return toDtos(listings.findByStatusInOrderByCreatedAtDesc(List.of(ListingStatus.ACTIVE, ListingStatus.RESERVED)), me);
    }

    @Transactional(readOnly = true)
    public List<ListingDto> mine(Long me) {
        requireBoard();
        return toDtos(listings.findByOwnerIdOrderByCreatedAtDesc(me), me);
    }

    @Transactional
    public ListingDto create(Long me, ListingInput in) {
        requireBoard();
        Listing l = new Listing();
        l.ownerId = me;
        apply(l, in, me);
        l.status = ListingStatus.ACTIVE;
        Listing saved = listings.save(l);
        notifyWishes(saved);
        return toDtos(List.of(saved), me).getFirst();
    }

    @Transactional
    public ListingDto update(Long me, Long id, ListingInput in) {
        requireBoard();
        Listing l = listings.findByIdAndOwnerId(id, me).orElseThrow(ApiException::notFound);
        apply(l, in, me);
        if (in.status() != null) {
            l.status = in.status();
        }
        return toDtos(List.of(listings.save(l)), me).getFirst();
    }

    @Transactional
    public void delete(Long me, Long id) {
        listings.delete(listings.findByIdAndOwnerId(id, me).orElseThrow(ApiException::notFound));
    }

    private void apply(Listing l, ListingInput in, Long me) {
        if (in.category() == null || in.title() == null || in.title().isBlank()) {
            throw ApiException.bad("required", "Category and title are required");
        }
        l.category = in.category();
        l.title = in.title().trim().substring(0, Math.min(150, in.title().trim().length()));
        l.description = in.description();
        l.calibre = in.calibre();
        l.price = in.price() == null || in.price().signum() < 0 ? null : in.price();
        l.location = in.location();
        l.permitRequired = needsPermit(in.category());
        l.weaponId = in.weaponId() != null && weapons.findByIdAndOwnerId(in.weaponId(), me).isPresent() ? in.weaponId() : null;
    }

    private List<ListingDto> toDtos(List<Listing> list, Long me) {
        if (list.isEmpty()) {
            return List.of();
        }
        Map<Long, Long> photo = new HashMap<>();
        for (Object[] row : attachments.firstPhotoPerListing(list.stream().map(l -> l.id).toList())) {
            photo.put((Long) row[0], (Long) row[1]);
        }
        Map<Long, String> names = new HashMap<>();
        List<ListingDto> out = new ArrayList<>();
        for (Listing l : list) {
            String seller = names.computeIfAbsent(l.ownerId, id -> users.findById(id).map(BoardService::shortName).orElse("?"));
            out.add(new ListingDto(l.id, l.category, l.title, l.description, l.calibre, l.price, l.permitRequired, l.location,
                    l.status, l.ownerId.equals(me) ? l.weaponId : null, seller, l.ownerId, l.ownerId.equals(me),
                    photo.get(l.id), l.createdAt));
        }
        return out;
    }

    static String shortName(User u) {
        return u.firstName + (u.lastName == null || u.lastName.isBlank() ? "" : " " + u.lastName.charAt(0) + ".");
    }

    // ---------------- messages ----------------

    public record MessageDto(Long id, Long listingId, String listingTitle, Long senderId, Long recipientId, String body,
                             Instant createdAt, Instant readAt, boolean mine) {
    }

    public record Conversation(Long userId, String name, String lastMessage, Instant lastAt, int unread, String listingTitle) {
    }

    @Transactional(readOnly = true)
    public List<Conversation> conversations(Long me) {
        requireBoard();
        Map<Long, List<Message>> byOther = new LinkedHashMap<>();
        for (Message m : messages.involving(me)) {
            Long other = m.senderId.equals(me) ? m.recipientId : m.senderId;
            byOther.computeIfAbsent(other, k -> new ArrayList<>()).add(m);
        }
        List<Conversation> out = new ArrayList<>();
        byOther.forEach((other, list) -> {
            Message last = list.getLast();
            int unread = (int) list.stream().filter(m -> m.recipientId.equals(me) && m.readAt == null).count();
            String title = list.stream().map(m -> m.listingTitle).filter(Objects::nonNull).reduce((a, b) -> b).orElse(null);
            out.add(new Conversation(other, users.findById(other).map(BoardService::shortName).orElse("?"),
                    last.body.length() > 120 ? last.body.substring(0, 120) + "…" : last.body, last.createdAt, unread, title));
        });
        out.sort((a, b) -> b.lastAt().compareTo(a.lastAt()));
        return out;
    }

    @Transactional
    public List<MessageDto> thread(Long me, Long other) {
        requireBoard();
        messages.markRead(me, other, Instant.now());
        return messages.involving(me).stream()
                .filter(m -> m.senderId.equals(other) || m.recipientId.equals(other))
                .map(m -> new MessageDto(m.id, m.listingId, m.listingTitle, m.senderId, m.recipientId, m.body, m.createdAt,
                        m.readAt, m.senderId.equals(me))).toList();
    }

    public long unread(Long me) {
        return messages.countByRecipientIdAndReadAtIsNull(me);
    }

    /**
     * Sends a message. Allowed to the owner of a listing (first contact), or to someone you already have a
     * conversation with. This prevents using messages to contact arbitrary users.
     */
    @Transactional
    public MessageDto send(Long me, Long recipientId, Long listingId, String body) {
        requireBoard();
        if (body == null || body.isBlank() || body.length() > 5000) {
            throw ApiException.bad("message_invalid", "Message must be 1 to 5000 characters");
        }
        Listing listing = listingId == null ? null : listings.findById(listingId).orElse(null);
        Long to = recipientId != null ? recipientId : listing == null ? null : listing.ownerId;
        if (to == null || to.equals(me)) {
            throw ApiException.bad("recipient_invalid", "Invalid recipient");
        }
        boolean aboutTheirListing = listing != null && listing.ownerId.equals(to);
        boolean existing = messages.involving(me).stream().anyMatch(m -> m.senderId.equals(to) || m.recipientId.equals(to));
        if (!aboutTheirListing && !existing) {
            throw ApiException.forbidden("recipient_not_allowed");
        }
        User recipient = users.findById(to).filter(u -> u.enabled).orElseThrow(ApiException::notFound);
        Message m = new Message();
        m.senderId = me;
        m.recipientId = to;
        m.listingId = listing == null ? null : listing.id;
        m.listingTitle = listing == null ? null : listing.title;
        m.body = body.trim();
        messages.save(m);
        User sender = users.findById(me).orElseThrow();
        mail.send(recipient.email, "Arsenal: " + Texts.newMessageSubject(recipient.language, shortName(sender)),
                Texts.newMessageBody(recipient.language, shortName(sender), m.listingTitle, props.publicUrl()), null);
        return new MessageDto(m.id, m.listingId, m.listingTitle, m.senderId, m.recipientId, m.body, m.createdAt, null, true);
    }

    // ---------------- wishlist ----------------

    public record WishDto(Long id, ListingCategory category, String keywords, String calibre, BigDecimal maxPrice,
                          boolean notifyEmail, List<ListingDto> matches, int newMatches) {
    }

    @Transactional(readOnly = true)
    public List<WishDto> wishes(Long me) {
        requireBoard();
        List<Listing> active = listings.findByStatusInOrderByCreatedAtDesc(List.of(ListingStatus.ACTIVE));
        List<WishDto> out = new ArrayList<>();
        for (Wish w : wishes.findByOwnerIdOrderByCreatedAtDesc(me)) {
            List<Listing> matches = active.stream().filter(w::matches).toList();
            int fresh = (int) matches.stream().filter(l -> w.lastSeenAt == null || l.createdAt.isAfter(w.lastSeenAt)).count();
            out.add(new WishDto(w.id, w.category, w.keywords, w.calibre, w.maxPrice, w.notifyEmail, toDtos(matches, me), fresh));
        }
        return out;
    }

    @Transactional
    public void saveWish(Long me, Long id, WishDto in) {
        requireBoard();
        Wish w = id == null ? new Wish() : wishes.findByIdAndOwnerId(id, me).orElseThrow(ApiException::notFound);
        if (in.keywords() == null || in.keywords().isBlank()) {
            throw ApiException.bad("required", "Keywords are required");
        }
        w.ownerId = me;
        w.category = in.category();
        w.keywords = in.keywords().trim();
        w.calibre = in.calibre();
        w.maxPrice = in.maxPrice();
        w.notifyEmail = in.notifyEmail();
        wishes.save(w);
    }

    @Transactional
    public void deleteWish(Long me, Long id) {
        wishes.delete(wishes.findByIdAndOwnerId(id, me).orElseThrow(ApiException::notFound));
    }

    @Transactional
    public void markWishesSeen(Long me) {
        Instant now = Instant.now();
        wishes.findByOwnerIdOrderByCreatedAtDesc(me).forEach(w -> {
            w.lastSeenAt = now;
            wishes.save(w);
        });
    }

    public int newWishMatches(Long me) {
        if (!settings.get().noticeboardEnabled) {
            return 0;
        }
        List<Listing> active = listings.findByStatusInOrderByCreatedAtDesc(List.of(ListingStatus.ACTIVE));
        int n = 0;
        for (Wish w : wishes.findByOwnerIdOrderByCreatedAtDesc(me)) {
            n += (int) active.stream().filter(w::matches).filter(l -> w.lastSeenAt == null || l.createdAt.isAfter(w.lastSeenAt)).count();
        }
        return n;
    }

    private void notifyWishes(Listing l) {
        for (Wish w : wishes.findAll()) {
            if (w.notifyEmail && w.matches(l)) {
                users.findById(w.ownerId).filter(u -> u.enabled).ifPresent(u -> mail.send(u.email,
                        "Arsenal: " + Texts.wishMatchSubject(u.language, l.title),
                        Texts.wishMatchBody(u.language, w.keywords, l.title, props.publicUrl()), null));
            }
        }
    }
}
