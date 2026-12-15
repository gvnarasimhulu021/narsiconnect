package com.narsiconnect.config;

import com.narsiconnect.model.User;
import com.narsiconnect.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DataInitializer {
    @Bean
    CommandLineRunner seedAdmin(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            // Remove admin as a normal chat user if it exists (admin uses dedicated credentials/dashboard)
            userRepository.findByHandle("admin@gmail.com").ifPresent(userRepository::delete);
            userRepository.findByHandle("admin@gamil.com").ifPresent(userRepository::delete);
        };
    }
}