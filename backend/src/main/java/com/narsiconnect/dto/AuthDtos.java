package com.narsiconnect.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AuthDtos {
    public static class RegisterRequest {
        @NotBlank public String name;
        @NotBlank public String handle;
        @NotBlank @Size(min = 4, message = "Password must be at least 4 characters")
        public String password;
        public String about;
    }

    public static class LoginRequest {
        @NotBlank public String handle;
        @NotBlank public String password;
    }

    public static class AuthResponse {
        public String token;
        public UserDto user;
        public AuthResponse(String token, UserDto user) { this.token = token; this.user = user; }
    }
}
