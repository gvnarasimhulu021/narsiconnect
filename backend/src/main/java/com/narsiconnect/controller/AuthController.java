package com.narsiconnect.controller;

import com.narsiconnect.dto.AuthDtos;
import com.narsiconnect.dto.UserDto;
import com.narsiconnect.model.User;
import com.narsiconnect.repository.UserRepository;
import com.narsiconnect.security.JwtService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final String adminHandle;
    private final String adminPassword;

    private static final String[] COLORS = {"#e57373","#7986cb","#4db6ac","#ffb74d","#a1887f","#ba68c8"};

    public AuthController(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
                          @Value("${app.admin.handle:admin@gmail.com}") String adminHandle,
                          @Value("${app.admin.password:admin@123}") String adminPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.adminHandle = adminHandle == null ? "admin@gmail.com" : adminHandle.trim().toLowerCase();
        this.adminPassword = adminPassword == null ? "admin@123" : adminPassword;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody AuthDtos.RegisterRequest req) {
        String handle = req.handle.trim().toLowerCase();
        if (handle.equalsIgnoreCase(adminHandle)) {
            return ResponseEntity.badRequest().body(Map.of("message", "This account is reserved."));
        }
        if (userRepository.existsByHandle(handle)) {
            return ResponseEntity.badRequest().body(Map.of("message", "This account already exists. Log in instead."));
        }
        User u = new User();
        u.setHandle(handle);
        u.setName(req.name.trim());
        u.setPasswordHash(passwordEncoder.encode(req.password));
        if (req.about != null && !req.about.trim().isEmpty()) u.setAbout(req.about.trim());
        u.setColor(COLORS[(int) (userRepository.count() % COLORS.length)]);
        u.setLastSeen(Instant.now());
        userRepository.save(u);
        String token = jwtService.generate(u.getHandle(), u.getId());
        return ResponseEntity.ok(new AuthDtos.AuthResponse(token, UserDto.from(u)));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody AuthDtos.LoginRequest req) {
        String handle = req.handle.trim().toLowerCase();

        // Admin login (credentials-based, not a chat user)
        if (handle.equalsIgnoreCase(adminHandle)) {
            if (!adminPassword.equals(req.password)) {
                return ResponseEntity.status(401).body(Map.of("message", "Wrong email/phone or password."));
            }
            UserDto admin = new UserDto();
            admin.id = -1L;
            admin.handle = adminHandle;
            admin.name = "Admin";
            admin.about = "NarsiConnect administrator";
            admin.color = "#008069";
            admin.online = true;
            admin.lastSeen = Instant.now();
            admin.role = "ADMIN";
            String token = jwtService.generate(admin.handle, admin.id);
            return ResponseEntity.ok(new AuthDtos.AuthResponse(token, admin));
        }

        User u = userRepository.findByHandle(handle).orElse(null);
        if (u == null || !passwordEncoder.matches(req.password, u.getPasswordHash())) {
            return ResponseEntity.status(401).body(Map.of("message", "Wrong email/phone or password."));
        }
        if (u.getBlockedUntil() != null && u.getBlockedUntil().isAfter(Instant.now())) {
            return ResponseEntity.status(403).body(Map.of("message", "Your account is temporarily blocked until " + u.getBlockedUntil().toString()));
        }
        // clear expired block
        if (u.getBlockedUntil() != null && !u.getBlockedUntil().isAfter(Instant.now())) {
            u.setBlockedUntil(null);
            userRepository.save(u);
        }
        String token = jwtService.generate(u.getHandle(), u.getId());
        return ResponseEntity.ok(new AuthDtos.AuthResponse(token, UserDto.from(u)));
    }
}
