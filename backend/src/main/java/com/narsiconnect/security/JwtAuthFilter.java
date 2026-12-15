package com.narsiconnect.security;

import com.narsiconnect.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private static final String ADMIN_HANDLE = "admin@gmail.com";

    public JwtAuthFilter(JwtService jwtService, UserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            try {
                String handle = jwtService.getHandle(token);
                if (handle != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                    if (ADMIN_HANDLE.equalsIgnoreCase(handle)) {
                        com.narsiconnect.model.User admin = new com.narsiconnect.model.User();
                        admin.setId(-1L);
                        admin.setHandle(ADMIN_HANDLE);
                        admin.setName("Admin");
                        admin.setRole("ADMIN");
                        var auth = new UsernamePasswordAuthenticationToken(admin, null, Collections.emptyList());
                        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    } else {
                        var user = userRepository.findByHandle(handle).orElse(null);
                        if (user != null) {
                            var auth = new UsernamePasswordAuthenticationToken(user, null, Collections.emptyList());
                            auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                            SecurityContextHolder.getContext().setAuthentication(auth);
                        }
                    }
                }
            } catch (Exception ignored) {
                // invalid token -> proceed unauthenticated
            }
        }
        filterChain.doFilter(request, response);
    }
}