package com.narsiconnect.dto;

import com.narsiconnect.model.Message;
import java.time.Instant;

public class MessageDto {
    public Long id;
    public Long senderId;
    public Long receiverId;
    public String type;
    public String content;
    public String fileName;
    public String fileSize;
    public String fileUrl;
    public int status;
    public Instant createdAt;

    public static MessageDto from(Message m) {
        MessageDto d = new MessageDto();
        d.id = m.getId();
        d.senderId = m.getSenderId();
        d.receiverId = m.getReceiverId();
        d.type = m.getType();
        d.content = m.getContent();
        d.fileName = m.getFileName();
        d.fileSize = m.getFileSize();
        d.fileUrl = m.getFileUrl();
        d.status = m.getStatus();
        d.createdAt = m.getCreatedAt();
        return d;
    }
}