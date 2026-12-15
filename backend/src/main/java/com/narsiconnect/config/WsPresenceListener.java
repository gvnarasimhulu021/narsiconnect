package com.narsiconnect.config;

import com.narsiconnect.service.ChatService;
import com.narsiconnect.service.PresenceService;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;

@Component
public class WsPresenceListener {
    private final PresenceService presenceService;
    private final ChatService chatService;

    public WsPresenceListener(PresenceService presenceService, ChatService chatService) {
        this.presenceService = presenceService;
        this.chatService = chatService;
    }

    @EventListener
    public void handleConnect(SessionConnectEvent event) {
        Long userId = userId(event.getUser(), event.getMessage() != null ? StompHeaderAccessor.wrap(event.getMessage()).getUser() : null);
        if (userId != null) {
            presenceService.markOnline(userId);
            chatService.markDeliveredForOnlineUser(userId);
        }
    }

    @EventListener
    public void handleDisconnect(SessionDisconnectEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        Principal p = accessor.getUser();
        Long userId = userId(p, null);
        if (userId != null) {
            presenceService.markOffline(userId);
        }
    }

    private Long userId(Principal a, Principal b) {
        Principal p = a != null ? a : b;
        if (p == null) return null;
        try { return Long.valueOf(p.getName()); } catch (Exception e) { return null; }
    }
}