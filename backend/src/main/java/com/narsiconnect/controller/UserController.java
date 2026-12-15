package com.narsiconnect.controller;

import com.narsiconnect.dto.ChatDtos;
import com.narsiconnect.dto.UserDto;
import com.narsiconnect.model.User;
import com.narsiconnect.repository.UserRepository;
import com.narsiconnect.service.PresenceService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserRepository userRepository;
    private final PresenceService presenceService;

    public UserController(UserRepository userRepository, PresenceService presenceService) {
        this.userRepository = userRepository;
        this.presenceService = presenceService;
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(@AuthenticationPrincipal User me) {
        return ResponseEntity.ok(UserDto.from(me));
    }

    @PutMapping("/me")
    public ResponseEntity<?> updateMe(@AuthenticationPrincipal User me, @RequestBody ChatDtos.ProfileUpdateRequest req) {
        User u = userRepository.findById(me.getId()).orElseThrow();
        if (req.name != null && !req.name.trim().isEmpty()) u.setName(req.name.trim());
        if (req.about != null && !req.about.trim().isEmpty()) u.setAbout(req.about.trim());
        if (req.avatarData != null) u.setAvatarData(req.avatarData.isEmpty() ? null : req.avatarData);
        userRepository.save(u);
        UserDto dto = UserDto.from(u);
        presenceService.broadcastProfile(dto);
        return ResponseEntity.ok(dto);
    }
}
