package com.example.demo.service;

import java.util.Collections;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.example.demo.entity.User;
import com.example.demo.repository.UserRepository;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    @Autowired
    private UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepository.findByEmail(email);

        // 1. User doesn't exist
        if (user == null) {
            throw new UsernameNotFoundException("No account found with email: " + email);
        }

        // 2. Block Google users from local login
        if ("GOOGLE".equals(user.getAuthProvider())) {
            throw new UsernameNotFoundException(
                "This account uses Google Login. Please use the Google button.");
        }

        // 3. Block GitHub users from local login
        if ("GITHUB".equals(user.getAuthProvider())) {
            throw new UsernameNotFoundException(
                "This account uses GitHub Login. Please use the GitHub button.");
        }

        // 4. ── NEW: Block unverified users ────────────────────
        // If they haven't clicked the verification link yet, deny login
        if (!user.isEnabled()) {
            throw new UsernameNotFoundException(
                "EMAIL_NOT_VERIFIED:" + email);
            // We encode the email in the message so the login page
            // can show a "Resend verification" link
        }

        // 5. All good — return authenticated user
        return new org.springframework.security.core.userdetails.User(
            user.getEmail(),
            user.getPassword(),
            Collections.singleton(new SimpleGrantedAuthority(user.getRole()))
        );
    }
}