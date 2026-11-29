package com.pleysje.web;

import com.pleysje.security.CurrentUser;
import com.pleysje.service.BoardService;
import com.pleysje.service.BoardService.Conversation;
import com.pleysje.service.BoardService.ListingDto;
import com.pleysje.service.BoardService.ListingInput;
import com.pleysje.service.BoardService.MessageDto;
import com.pleysje.service.BoardService.WishDto;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class BoardController {

    private final BoardService board;
    private final CurrentUser current;

    public BoardController(BoardService board, CurrentUser current) {
        this.board = board;
        this.current = current;
    }

    @GetMapping("/api/board/listings")
    public List<ListingDto> listings() {
        return board.board(current.id());
    }

    @GetMapping("/api/board/mine")
    public List<ListingDto> mine() {
        return board.mine(current.id());
    }

    @PostMapping("/api/board/listings")
    public ListingDto create(@RequestBody ListingInput in) {
        return board.create(current.id(), in);
    }

    @PutMapping("/api/board/listings/{id}")
    public ListingDto update(@PathVariable Long id, @RequestBody ListingInput in) {
        return board.update(current.id(), id, in);
    }

    @DeleteMapping("/api/board/listings/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        board.delete(current.id(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/messages")
    public List<Conversation> conversations() {
        return board.conversations(current.id());
    }

    @GetMapping("/api/messages/{userId}")
    public List<MessageDto> thread(@PathVariable Long userId) {
        return board.thread(current.id(), userId);
    }

    public record SendRequest(Long recipientId, Long listingId, String body) {
    }

    @PostMapping("/api/messages")
    public MessageDto send(@RequestBody SendRequest req) {
        return board.send(current.id(), req.recipientId(), req.listingId(), req.body());
    }

    /** Badge counts for the navigation. */
    @GetMapping("/api/notifications")
    public Map<String, Long> counts() {
        Long me = current.id();
        return Map.of("unreadMessages", board.unread(me), "newWishMatches", (long) board.newWishMatches(me));
    }

    @GetMapping("/api/board/wishes")
    public List<WishDto> wishes() {
        return board.wishes(current.id());
    }

    @PostMapping("/api/board/wishes")
    public ResponseEntity<Void> createWish(@RequestBody WishDto in) {
        board.saveWish(current.id(), null, in);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/api/board/wishes/{id}")
    public ResponseEntity<Void> updateWish(@PathVariable Long id, @RequestBody WishDto in) {
        board.saveWish(current.id(), id, in);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/api/board/wishes/{id}")
    public ResponseEntity<Void> deleteWish(@PathVariable Long id) {
        board.deleteWish(current.id(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/board/wishes/seen")
    public ResponseEntity<Void> seen() {
        board.markWishesSeen(current.id());
        return ResponseEntity.noContent().build();
    }
}
