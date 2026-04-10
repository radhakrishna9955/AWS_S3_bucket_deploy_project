package com.example.demo.repository;
 
import org.springframework.data.jpa.repository.JpaRepository;
import com.example.demo.entity.User;
 
public interface UserRepository extends JpaRepository<User, Long> {
 
    // Existing — find user by email
    User findByEmail(String email);
 
    // NEW — find user by email verification token (used in /verify-email endpoint)
    User findByVerificationToken(String verificationToken);
}