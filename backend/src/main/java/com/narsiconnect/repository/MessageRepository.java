package com.narsiconnect.repository;

import com.narsiconnect.model.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {
    @Query("SELECT m FROM Message m WHERE (m.senderId = :a AND m.receiverId = :b) OR (m.senderId = :b AND m.receiverId = :a) ORDER BY m.createdAt ASC")
    List<Message> findConversation(@Param("a") Long a, @Param("b") Long b);

    @Query("SELECT m FROM Message m WHERE m.receiverId = :userId AND m.senderId = :fromId AND m.status < 2")
    List<Message> findUnreadFrom(@Param("userId") Long userId, @Param("fromId") Long fromId);

    @Query("SELECT COUNT(m) FROM Message m WHERE m.receiverId = :userId AND m.senderId = :fromId AND m.status < 2")
    long countUnreadFrom(@Param("userId") Long userId, @Param("fromId") Long fromId);

    void deleteBySenderIdOrReceiverId(Long senderId, Long receiverId);
}