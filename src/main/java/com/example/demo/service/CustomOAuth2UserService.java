package com.example.demo.service;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

import com.example.demo.entity.User;
import com.example.demo.repository.UserRepository;

@Service
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    @Autowired
    private UserRepository userRepository;

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        OAuth2User oAuth2User = super.loadUser(userRequest);

        try {
            // ── Detect which provider (google or github) ───────────
            String provider = userRequest.getClientRegistration()
                                         .getRegistrationId()
                                         .toUpperCase(); // "GOOGLE" or "GITHUB"

            String email;
            String firstName;
            String lastName;
            String picture;

            if ("GOOGLE".equals(provider)) {
                // Google gives email directly and always
                email     = oAuth2User.getAttribute("email");
                String fullName = oAuth2User.getAttribute("name");
                firstName = fullName != null ? fullName.split(" ")[0] : "User";
                lastName  = fullName != null && fullName.contains(" ")
                            ? fullName.substring(fullName.indexOf(" ") + 1) : "";
                picture   = oAuth2User.getAttribute("picture");

            } else {
                // GitHub — email may be private
                String login = oAuth2User.getAttribute("login");
                email = oAuth2User.getAttribute("email");
                if (email == null || email.isBlank()) {
                    email = login + "@github.com";
                }
                String fullName = oAuth2User.getAttribute("name");
                firstName = fullName != null ? fullName : login;
                lastName  = "(GitHub)";
                picture   = oAuth2User.getAttribute("avatar_url");
            }

            // ── Role ───────────────────────────────────────────────
            String role = "radhakrishnagandepalli@gmail.com".equals(email)
                          ? "ROLE_ADMIN" : "ROLE_USER";

            // ── Save/update user ───────────────────────────────────
            User user = userRepository.findByEmail(email);
            if (user == null) {
                user = new User();
                user.setEmail(email);
                user.setFirstName(firstName);
                user.setLastName(lastName);
                user.setRole(role);
                user.setAuthProvider(provider);
                if (picture != null) user.setProfilePicture(picture);
                userRepository.save(user);
            } else {
                // Update role if missing
                if (user.getRole() == null || user.getRole().isBlank()) {
                    user.setRole(role);
                    userRepository.save(user);
                }
            }

            // ── Build attributes map with email as key ─────────────
            Map<String, Object> attrs = new HashMap<>(oAuth2User.getAttributes());
            attrs.put("email", email);

            return new DefaultOAuth2User(
                Collections.singleton(new SimpleGrantedAuthority(user.getRole())),
                attrs,
                "email"  // nameAttributeKey — works for both Google & GitHub
            );

        } catch (Exception e) {
            System.err.println("OAuth2 Error [" +
                userRequest.getClientRegistration().getRegistrationId() + "]: "
                + e.getMessage());
            throw new OAuth2AuthenticationException(e.getMessage());
        }
    }
}