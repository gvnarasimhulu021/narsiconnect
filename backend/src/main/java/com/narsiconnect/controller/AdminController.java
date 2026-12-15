package com.narsiconnect.controller;

import com.narsiconnect.dto.UserDto;
import com.narsiconnect.model.User;
import com.narsiconnect.repository.MessageRepository;
import com.narsiconnect.repository.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final UserRepository userRepository;
    private final MessageRepository messageRepository;

    public AdminController(UserRepository userRepository, MessageRepository messageRepository) {
        this.userRepository = userRepository;
        this.messageRepository = messageRepository;
    }

    private boolean isAdmin(User me) {
        return me != null && "ADMIN".equalsIgnoreCase(me.getRole());
    }

    @GetMapping("/stats")
    public ResponseEntity<?> stats(@AuthenticationPrincipal User me) {
        if (!isAdmin(me)) return ResponseEntity.status(403).body(Map.of("message", "Admin access required"));
        long users = userRepository.findAll().stream().filter(u -> !"ADMIN".equalsIgnoreCase(u.getRole())).count();
        long messages = messageRepository.count();
        long online = userRepository.findAll().stream().filter(u -> !"ADMIN".equalsIgnoreCase(u.getRole()) && u.isOnline()).count();
        return ResponseEntity.ok(Map.of(
                "users", users,
                "messages", messages,
                "onlineUsers", online
        ));
    }

    @GetMapping("/users")
    public ResponseEntity<?> users(@AuthenticationPrincipal User me) {
        if (!isAdmin(me)) return ResponseEntity.status(403).body(Map.of("message", "Admin access required"));
        return ResponseEntity.ok(userRepository.findAll().stream()
                .filter(u -> !"ADMIN".equalsIgnoreCase(u.getRole()))
                .sorted(Comparator.comparing(User::getCreatedAt).reversed())
                .map(UserDto::from)
                .collect(Collectors.toList()));
    }

    @DeleteMapping("/users/{id}")
    @Transactional
    public ResponseEntity<?> deleteUser(@AuthenticationPrincipal User me, @PathVariable Long id) {
        if (!isAdmin(me)) return ResponseEntity.status(403).body(Map.of("message", "Admin access required"));
        User target = userRepository.findById(id).orElse(null);
        if (target == null) return ResponseEntity.status(404).body(Map.of("message", "User not found"));
        if ("ADMIN".equalsIgnoreCase(target.getRole())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Admin account cannot be deleted"));
        }
        messageRepository.deleteBySenderIdOrReceiverId(target.getId(), target.getId());
        userRepository.delete(target);
        return ResponseEntity.ok(Map.of("ok", true));
    }

    public static class BlockRequest { public Integer minutes; }

    @PostMapping("/users/{id}/block")
    public ResponseEntity<?> blockUser(@AuthenticationPrincipal User me, @PathVariable Long id, @RequestBody(required = false) BlockRequest req) {
        if (!isAdmin(me)) return ResponseEntity.status(403).body(Map.of("message", "Admin access required"));
        User target = userRepository.findById(id).orElse(null);
        if (target == null) return ResponseEntity.status(404).body(Map.of("message", "User not found"));
        if ("ADMIN".equalsIgnoreCase(target.getRole())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Admin account cannot be blocked"));
        }
        int minutes = (req == null || req.minutes == null || req.minutes <= 0) ? 60 : req.minutes;
        target.setBlockedUntil(Instant.now().plus(minutes, ChronoUnit.MINUTES));
        target.setOnline(false);
        userRepository.save(target);
        return ResponseEntity.ok(UserDto.from(target));
    }

    @PostMapping("/users/{id}/unblock")
    public ResponseEntity<?> unblockUser(@AuthenticationPrincipal User me, @PathVariable Long id) {
        if (!isAdmin(me)) return ResponseEntity.status(403).body(Map.of("message", "Admin access required"));
        User target = userRepository.findById(id).orElse(null);
        if (target == null) return ResponseEntity.status(404).body(Map.of("message", "User not found"));
        target.setBlockedUntil(null);
        userRepository.save(target);
        return ResponseEntity.ok(UserDto.from(target));
    }
}