package com.narsiconnect.controller;

import com.narsiconnect.dto.ChatDtos;
import com.narsiconnect.dto.MessageDto;
import com.narsiconnect.dto.UserDto;
import com.narsiconnect.model.User;
import com.narsiconnect.service.ChatService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ChatController {
    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @GetMapping("/contacts")
    public List<com.narsiconnect.dto.ChatDtos.ContactSummary> contacts(@AuthenticationPrincipal User me) {
        return chatService.listContactSummaries(me);
    }

    @GetMapping("/users/search")
    public List<com.narsiconnect.dto.UserDto> searchUsers(@AuthenticationPrincipal User me, @RequestParam("q") String q) {
        return chatService.searchUsers(me, q);
    }

    @GetMapping("/messages/{otherId}")
    public List<MessageDto> messages(@AuthenticationPrincipal User me, @PathVariable Long otherId) {
        chatService.markRead(me, otherId);
        return chatService.getConversation(me, otherId);
    }

    @PostMapping("/messages")
    public MessageDto send(@AuthenticationPrincipal User me, @Valid @RequestBody ChatDtos.SendMessageRequest req) {
        return chatService.sendMessage(me, req);
    }

    @PostMapping("/messages/{fromId}/read")
    public ResponseEntity<?> markRead(@AuthenticationPrincipal User me, @PathVariable Long fromId) {
        chatService.markRead(me, fromId);
        return ResponseEntity.ok(Map.of("ok", true));
    }

    @GetMapping("/messages/{fromId}/unread")
    public Map<String, Long> unread(@AuthenticationPrincipal User me, @PathVariable Long fromId) {
        return Map.of("count", chatService.unreadCount(me, fromId));
    }
}
