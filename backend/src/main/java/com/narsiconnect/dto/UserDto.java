package com.narsiconnect.dto;

import com.narsiconnect.model.User;
import java.time.Instant;

public class UserDto {
    public Long id;
    public String handle;
    public String name;
    public String about;
    public String avatarData;
    public String color;
    public boolean online;
    public Instant lastSeen;
    public String role;
    public Instant blockedUntil;
    public boolean blocked;

    public static UserDto from(User u) {
        UserDto d = new UserDto();
        d.id = u.getId();
        d.handle = u.getHandle();
        d.name = u.getName();
        d.about = u.getAbout();
        d.avatarData = u.getAvatarData();
        d.color = u.getColor();
        d.online = u.isOnline();
        d.lastSeen = u.getLastSeen();
        d.role = u.getRole() == null ? "USER" : u.getRole();
        d.blockedUntil = u.getBlockedUntil();
        d.blocked = u.getBlockedUntil() != null && u.getBlockedUntil().isAfter(Instant.now());
        return d;
    }
}