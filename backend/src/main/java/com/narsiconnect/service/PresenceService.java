package com.narsiconnect.service;

import com.narsiconnect.dto.UserDto;
import com.narsiconnect.repository.UserRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class PresenceService {
    private final UserRepository userRepository;
    private final SimpMessagingTemplate messaging;
    // userId -> active session count
    private final ConcurrentHashMap<Long, Integer> sessions = new ConcurrentHashMap<>();

    public PresenceService(UserRepository userRepository, SimpMessagingTemplate messaging) {
        this.userRepository = userRepository;
        this.messaging = messaging;
    }

    public void markOnline(Long userId) {
        sessions.merge(userId, 1, Integer::sum);
        userRepository.findById(userId).ifPresent(u -> {
            u.setOnline(true);
            u.setLastSeen(Instant.now());
            userRepository.save(u);
            broadcast(u.getId(), true, u.getLastSeen());
        });
    }

    public void markOffline(Long userId) {
        sessions.compute(userId, (k, v) -> (v == null || v <= 1) ? 0 : v - 1);
        if (sessions.getOrDefault(userId, 0) <= 0) {
            sessions.remove(userId);
            userRepository.findById(userId).ifPresent(u -> {
                u.setOnline(false);
                u.setLastSeen(Instant.now());
                userRepository.save(u);
                broadcast(u.getId(), false, u.getLastSeen());
            });
        }
    }

    public boolean isOnline(Long userId) {
        return sessions.getOrDefault(userId, 0) > 0;
    }

    private void broadcast(Long userId, boolean online, Instant lastSeen) {
        messaging.convertAndSend("/topic/presence", Map.of(
                "userId", userId,
                "online", online,
                "lastSeen", lastSeen.toString()
        ));
    }

    public void broadcastProfile(UserDto dto) {
        messaging.convertAndSend("/topic/profile", dto);
    }
}
