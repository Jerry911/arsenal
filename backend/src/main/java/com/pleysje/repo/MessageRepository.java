package com.pleysje.repo;

import com.pleysje.domain.Message;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface MessageRepository extends JpaRepository<Message, Long> {

    @Query("select m from Message m where m.senderId = ?1 or m.recipientId = ?1 order by m.createdAt")
    List<Message> involving(Long userId);

    long countByRecipientIdAndReadAtIsNull(Long userId);

    @Modifying
    @Query("update Message m set m.readAt = ?3 where m.recipientId = ?1 and m.senderId = ?2 and m.readAt is null")
    int markRead(Long recipientId, Long senderId, Instant when);

    @Modifying
    @Query("delete from Message m where m.senderId = ?1 or m.recipientId = ?1")
    void deleteInvolving(Long userId);
}
