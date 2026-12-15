package com.narsiconnect.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;

public class ChatDtos {
    public static class SendMessageRequest {
        @NotNull public Long receiverId;
        public String type = "text";
        public String content;
        public String fileName;
        public String fileSize;
        public String fileUrl;
    }

    public static class ConversationResponse {
        public UserDto user;
        public List<MessageDto> messages;
        public long unread;
        public ConversationResponse(UserDto user, List<MessageDto> messages, long unread) {
            this.user = user; this.messages = messages; this.unread = unread;
        }
    }

    public static class ContactSummary {
        public UserDto user;
        public MessageDto lastMessage;
        public long unread;
        public ContactSummary(UserDto user, MessageDto lastMessage, long unread) {
            this.user = user; this.lastMessage = lastMessage; this.unread = unread;
        }
    }

    public static class ProfileUpdateRequest {
        public String name;
        public String about;
        public String avatarData;
    }
}