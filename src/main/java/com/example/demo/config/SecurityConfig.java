package com.example.demo.config;

import java.io.IOException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

import com.example.demo.repository.UserRepository;
import com.example.demo.service.CustomOAuth2UserService;
import com.example.demo.service.CustomUserDetailsService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Autowired private CustomOAuth2UserService customOAuth2UserService;
    @Autowired private CustomUserDetailsService customUserDetailsService;
    @Autowired private UserRepository userRepository;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // ══════════════════════════════════════════════════════════
    // SUCCESS HANDLER
    // After login: ROLE_ADMIN → /admin, ROLE_USER → /dashboard
    // ══════════════════════════════════════════════════════════
    @Bean
    public AuthenticationSuccessHandler roleBasedSuccessHandler() {
        return new AuthenticationSuccessHandler() {
            @Override
            public void onAuthenticationSuccess(HttpServletRequest req,
                                                HttpServletResponse res,
                                                Authentication auth) throws IOException {
                if (auth.getAuthorities()
                        .contains(new SimpleGrantedAuthority("ROLE_ADMIN"))) {
                    res.sendRedirect("/admin");
                } else {
                    // ── Check if a non-admin tried to use the admin portal ──
                    String portal = req.getParameter("portal");
                    if ("admin".equals(portal)) {
                        // Log them out and send back to admin-login with error
                        req.getSession().invalidate();
                        res.sendRedirect("/admin-login?notAdmin");
                    } else {
                        res.sendRedirect("/dashboard");
                    }
                }
            }
        };
    }

    // ══════════════════════════════════════════════════════════
    // FAILURE HANDLER
    // Reads the exception message to decide where to redirect:
    //   EMAIL_NOT_VERIFIED → /login?notVerified&email=xxx
    //   came from admin portal → /admin-login?error
    //   normal user login fail → /login?error
    // ══════════════════════════════════════════════════════════
    @Bean
    public AuthenticationFailureHandler customFailureHandler() {
        return new AuthenticationFailureHandler() {
            @Override
            public void onAuthenticationFailure(HttpServletRequest req,
                                                HttpServletResponse res,
                                                AuthenticationException ex)
                    throws IOException {

                String msg    = ex.getMessage();
                String portal = req.getParameter("portal"); // "admin" or null

                // ── Email not verified ─────────────────────────────
                if (msg != null && msg.startsWith("EMAIL_NOT_VERIFIED:")) {
                    String email = msg.replace("EMAIL_NOT_VERIFIED:", "");
                    res.sendRedirect("/login?notVerified&email=" +
                        java.net.URLEncoder.encode(email,
                            java.nio.charset.StandardCharsets.UTF_8));
                    return;
                }

                // ── Failed on admin portal → back to admin-login ───
                if ("admin".equals(portal)) {
                    res.sendRedirect("/admin-login?error");
                    return;
                }

                // ── Normal user login failure ──────────────────────
                res.sendRedirect("/login?error");
            }
        };
    }

    // ══════════════════════════════════════════════════════════
    // SECURITY FILTER CHAIN
    // ══════════════════════════════════════════════════════════
    @Bean
    public SecurityFilterChain security(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                    "/", "/login", "/admin-login",
                    "/register", "/register-success",
                    "/verify-email", "/verify-result",
                    "/resend-verification",
                    "/forgot-password", "/reset-password",
                    "/css/**", "/js/**", "/images/**",
                    "/webjars/**", "/favicon.ico"
                ).permitAll()
                .requestMatchers("/admin/**").hasAuthority("ROLE_ADMIN")
                .anyRequest().authenticated()
            )

            // ── Form login (both user & admin post here) ───────────
            .formLogin(form -> form
                .loginPage("/login")
                .usernameParameter("email")
                .passwordParameter("password")
                .successHandler(roleBasedSuccessHandler())
                .failureHandler(customFailureHandler())
                .permitAll()
            )

            // ── Google + GitHub OAuth2 ─────────────────────────────
            .oauth2Login(oauth -> oauth
                .loginPage("/login")
                .userInfoEndpoint(u -> u.userService(customOAuth2UserService))
                .successHandler(roleBasedSuccessHandler())
                .failureUrl("/login?oauthError")
            )

            // ── Logout ─────────────────────────────────────────────
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
                .permitAll()
            )

            // ── Disable CSRF for simplicity (re-enable in prod with tokens) ──
            .csrf(csrf -> csrf.disable());

        return http.build();
    }
}
