package com.narsiconnect.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "users")
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String handle; // email or phone (login id)

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String passwordHash;

    private String about = "Hey there! I am using NarsiConnect";

    @Lob
    @Column(columnDefinition = "TEXT")
    private String avatarData; // data URL for local simplicity

    private String color = "#4db6ac";
    private boolean online;
    private Instant lastSeen = Instant.now();
    private Instant createdAt = Instant.now();
    private String role = "USER"; // USER or ADMIN
    private Instant blockedUntil;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getHandle() { return handle; }
    public void setHandle(String handle) { this.handle = handle; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getAbout() { return about; }
    public void setAbout(String about) { this.about = about; }
    public String getAvatarData() { return avatarData; }
    public void setAvatarData(String avatarData) { this.avatarData = avatarData; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public boolean isOnline() { return online; }
    public void setOnline(boolean online) { this.online = online; }
    public Instant getLastSeen() { return lastSeen; }
    public void setLastSeen(Instant lastSeen) { this.lastSeen = lastSeen; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public Instant getBlockedUntil() { return blockedUntil; }
    public void setBlockedUntil(Instant blockedUntil) { this.blockedUntil = blockedUntil; }
}