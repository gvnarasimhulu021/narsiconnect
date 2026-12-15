package com.narsiconnect.repository;

import com.narsiconnect.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByHandle(String handle);
    boolean existsByHandle(String handle);
}
