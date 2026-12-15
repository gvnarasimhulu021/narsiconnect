package com.narsiconnect.service;

import com.narsiconnect.dto.ChatDtos;
import com.narsiconnect.dto.MessageDto;
import com.narsiconnect.dto.UserDto;
import com.narsiconnect.model.Message;
import com.narsiconnect.model.User;
import com.narsiconnect.repository.MessageRepository;
import com.narsiconnect.repository.UserRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class ChatService {
    private final UserRepository userRepository;
    private final MessageRepository messageRepository;
    private final SimpMessagingTemplate messaging;
    private final PresenceService presenceService;

    public ChatService(UserRepository userRepository, MessageRepository messageRepository,
                       SimpMessagingTemplate messaging, PresenceService presenceService) {
        this.userRepository = userRepository;
        this.messageRepository = messageRepository;
        this.messaging = messaging;
        this.presenceService = presenceService;
    }

    public List<UserDto> listContacts(User me) {
        return userRepository.findAll().stream()
                .filter(u -> !u.getId().equals(me.getId()))
                .filter(u -> !"ADMIN".equalsIgnoreCase(u.getRole()))
                .sorted(Comparator.comparing(User::getName, String.CASE_INSENSITIVE_ORDER))
                .map(u -> {
                    UserDto d = UserDto.from(u);
                    d.online = presenceService.isOnline(u.getId());
                    return d;
                })
                .collect(Collectors.toList());
    }

    public List<com.narsiconnect.dto.ChatDtos.ContactSummary> listContactSummaries(User me) {
        return userRepository.findAll().stream()
                .filter(u -> !u.getId().equals(me.getId()))
                .filter(u -> !"ADMIN".equalsIgnoreCase(u.getRole()))
                .map(u -> {
                    List<Message> convo = messageRepository.findConversation(me.getId(), u.getId());
                    if (convo.isEmpty()) return null; // only show users with existing conversations
                    UserDto d = UserDto.from(u);
                    d.online = presenceService.isOnline(u.getId());
                    MessageDto last = MessageDto.from(convo.get(convo.size() - 1));
                    long unread = messageRepository.countUnreadFrom(me.getId(), u.getId());
                    return new com.narsiconnect.dto.ChatDtos.ContactSummary(d, last, unread);
                })
                .filter(java.util.Objects::nonNull)
                .sorted((a, b) -> {
                    java.time.Instant ta = a.lastMessage != null ? a.lastMessage.createdAt : java.time.Instant.EPOCH;
                    java.time.Instant tb = b.lastMessage != null ? b.lastMessage.createdAt : java.time.Instant.EPOCH;
                    int cmp = tb.compareTo(ta);
                    if (cmp != 0) return cmp;
                    return a.user.name.compareToIgnoreCase(b.user.name);
                })
                .collect(Collectors.toList());
    }

    public List<UserDto> searchUsers(User me, String q) {
        String needle = q == null ? "" : q.trim().toLowerCase();
        if (needle.length() < 2) return List.of();
        return userRepository.findAll().stream()
                .filter(u -> !u.getId().equals(me.getId()))
                .filter(u -> !"ADMIN".equalsIgnoreCase(u.getRole()))
                .filter(u -> (u.getName() != null && u.getName().toLowerCase().contains(needle))
                        || (u.getHandle() != null && u.getHandle().toLowerCase().contains(needle)))
                .sorted(Comparator.comparing(User::getName, String.CASE_INSENSITIVE_ORDER))
                .limit(20)
                .map(u -> {
                    UserDto d = UserDto.from(u);
                    d.online = presenceService.isOnline(u.getId());
                    return d;
                })
                .collect(Collectors.toList());
    }

    public List<MessageDto> getConversation(User me, Long otherId) {
        return messageRepository.findConversation(me.getId(), otherId).stream()
                .map(MessageDto::from).collect(Collectors.toList());
    }

    @Transactional
    public MessageDto sendMessage(User me, ChatDtos.SendMessageRequest req) {
        User other = userRepository.findById(req.receiverId)
                .orElseThrow(() -> new NoSuchElementException("User not found"));
        Message m = new Message();
        m.setSenderId(me.getId());
        m.setReceiverId(other.getId());
        m.setType(req.type == null ? "text" : req.type);
        m.setContent(req.content);
        m.setFileName(req.fileName);
        m.setFileSize(req.fileSize);
        m.setFileUrl(req.fileUrl);
        m.setStatus(presenceService.isOnline(other.getId()) ? 1 : 0); // delivered if online, else sent
        messageRepository.save(m);

        MessageDto dto = MessageDto.from(m);
        // notify receiver in real time
        messaging.convertAndSendToUser(String.valueOf(other.getId()), "/queue/messages", dto);
        // also echo to sender's other sessions
        messaging.convertAndSendToUser(String.valueOf(me.getId()), "/queue/messages", dto);
        return dto;
    }

    @Transactional
    public void markRead(User me, Long fromId) {
        List<Message> unread = messageRepository.findUnreadFrom(me.getId(), fromId);
        if (unread.isEmpty()) return;
        List<Long> ids = new ArrayList<>();
        for (Message m : unread) { m.setStatus(2); ids.add(m.getId()); }
        messageRepository.saveAll(unread);
        Map<String, Object> payload = Map.of("type", "read", "readerId", me.getId(), "fromId", fromId, "messageIds", ids);
        messaging.convertAndSendToUser(String.valueOf(fromId), "/queue/status", payload);
        messaging.convertAndSendToUser(String.valueOf(me.getId()), "/queue/status", payload);
    }

    @Transactional
    public void markDeliveredForOnlineUser(Long userId) {
        // When a user comes online, mark messages sent to them (status 0) as delivered
        // and notify senders. Simple approach: scan contacts.
        List<User> others = userRepository.findAll();
        for (User other : others) {
            if (other.getId().equals(userId)) continue;
            List<Message> convo = messageRepository.findConversation(userId, other.getId());
            List<Message> toDeliver = new ArrayList<>();
            for (Message m : convo) {
                if (Objects.equals(m.getReceiverId(), userId) && m.getStatus() == 0) {
                    m.setStatus(1);
                    toDeliver.add(m);
                }
            }
            if (!toDeliver.isEmpty()) {
                messageRepository.saveAll(toDeliver);
                List<Long> ids = toDeliver.stream().map(Message::getId).toList();
                Map<String, Object> payload = Map.of("type", "delivered", "receiverId", userId, "messageIds", ids);
                messaging.convertAndSendToUser(String.valueOf(other.getId()), "/queue/status", payload);
                messaging.convertAndSendToUser(String.valueOf(userId), "/queue/status", payload);
            }
        }
    }

    public long unreadCount(User me, Long fromId) {
        return messageRepository.countUnreadFrom(me.getId(), fromId);
    }
}
