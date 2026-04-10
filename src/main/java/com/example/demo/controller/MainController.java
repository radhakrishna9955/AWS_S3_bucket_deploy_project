package com.example.demo.controller;

import java.io.IOException;
import java.security.Principal;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import com.example.demo.entity.Otp;
import com.example.demo.entity.User;
import com.example.demo.repository.FileRequestRepository;
import com.example.demo.repository.OtpRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.EmailService;
import com.example.demo.service.OtpService;
import com.example.demo.service.S3Service;

@Controller
public class MainController {

    @Autowired private OtpService otpService;
    @Autowired private EmailService emailService;
    @Autowired private OtpRepository otpRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private FileRequestRepository fileRequestRepository;
    @Autowired private S3Service s3Service;

    @Value("${app.base-url}")
    private String baseUrl;

    // ══════════════════════════════════════════════════════════
    // FAKE / DISPOSABLE EMAIL BLOCKLIST
    // ══════════════════════════════════════════════════════════
    private static final Set<String> BLOCKED_DOMAINS = new HashSet<>(Arrays.asList(
        "mailinator.com","guerrillamail.com","guerrillamail.net","guerrillamail.org",
        "guerrillamail.biz","guerrillamail.de","guerrillamailblock.com","grr.la",
        "guerrillamail.info","tempmail.com","temp-mail.org","temp-mail.io",
        "throwaway.email","throwam.com","yopmail.com","yopmail.fr","cool.fr.nf",
        "jetable.fr.nf","nospam.ze.tc","nomail.xl.cx","mega.zik.dj","speed.1s.fr",
        "courriel.fr.nf","moncourrier.fr.nf","monemail.fr.nf","monmail.fr.nf",
        "spam4.me","trashmail.com","trashmail.me","trashmail.net","trashmail.at",
        "trashmail.io","trashmail.org","dispostable.com","discard.email",
        "fakeinbox.com","fakeinbox.net","mailnull.com","spamgourmet.com",
        "spamgourmet.net","10minutemail.com","10minutemail.net","10minutemail.org",
        "10minutemail.co.za","10minutemail.de","maildrop.cc","mailnesia.com",
        "spamfree24.org","mintemail.com","tempinbox.com","getairmail.com",
        "filzmail.com","binkmail.com","bobmail.info","chammy.info","devnullmail.com",
        "safetymail.info","spam.la","spaml.de","spamspot.com","sharklasers.com",
        "mailexpire.com","mailfreeonline.com","mailin8r.com","mailincubator.com",
        "mailme.lv","mailme24.com","mailmetrash.com","mailmoat.com","mailnew.com",
        "mailscrap.com","mailseal.de","mailshell.com","mailzilla.com",
        "meltmail.com","mytrashmail.com","noclickemail.com","obobbo.com",
        "opentrash.com","pookmail.com","proxymail.eu","rtrtr.com",
        "tafmail.com","teewars.org","teleworm.us","tempalias.com",
        "tempe-mail.com","tempemail.biz","tempemail.com","tempemail.net",
        "tempmail.eu","tempmail.it","tempr.email","trbvm.com","turual.com",
        "tmailinator.com","wegwerfadresse.de","wegwerfemail.de",
        "wegwerfmail.de","wegwerfmail.net","wegwerfmail.org",
        "weg-werf-email.de","xagloo.com","xemaps.com","xents.com",
        "xmaily.com","yepmail.net","zehnminuten.de","zehnminutenmail.de",
        "zippymail.info","zoemail.net","zoemail.org","zomg.info"
    ));

    private static final Set<String> ALLOWED_EXACT_DOMAINS = new HashSet<>(Arrays.asList(
        "gmail.com","googlemail.com",
        "yahoo.com","yahoo.in","yahoo.co.in","yahoo.co.uk","yahoo.co.jp",
        "yahoo.fr","yahoo.de","yahoo.es","yahoo.com.br","yahoo.com.au",
        "outlook.com","outlook.in","hotmail.com","hotmail.in","hotmail.co.uk",
        "hotmail.fr","live.com","live.in","icloud.com","me.com","mac.com",
        "protonmail.com","proton.me","zoho.com","zohomail.com",
        "rediffmail.com","yandex.com","yandex.ru","msn.com","aol.com",
        "mail.com","gmx.com","gmx.net","tutanota.com","tuta.io",
        "fastmail.com","pm.me"
    ));

    private static final Set<String> ALLOWED_SUFFIXES = new HashSet<>(Arrays.asList(
        ".edu",".edu.in",".ac.in",".ac.uk",".gov",".gov.in",
        ".org",".org.in",".co.in",".nic.in"
    ));

    private boolean isEmailAllowed(String email) {
        if (email == null || !email.contains("@")) return false;
        String domain = email.substring(email.indexOf("@") + 1).toLowerCase().trim();
        if (BLOCKED_DOMAINS.contains(domain)) return false;
        if (ALLOWED_EXACT_DOMAINS.contains(domain)) return true;
        for (String suffix : ALLOWED_SUFFIXES) {
            if (domain.endsWith(suffix)) return true;
        }
        return false;
    }

    // ══════════════════════════════════════════════════════════
    // LANDING PAGE
    // ══════════════════════════════════════════════════════════
    @GetMapping("/")
    public String index() { return "index"; }

    // ══════════════════════════════════════════════════════════
    // LOGIN PAGES
    // ══════════════════════════════════════════════════════════
    @GetMapping("/login")
    public String login() { return "login"; }

    @GetMapping("/admin-login")
    public String adminLogin() { return "admin-login"; }

    // ══════════════════════════════════════════════════════════
    // REGISTER — GET
    // ══════════════════════════════════════════════════════════
    @GetMapping("/register")
    public String showRegister() { return "register"; }

    // ══════════════════════════════════════════════════════════
    // REGISTER — POST
    // Saves user as DISABLED, sends verification email
    // ══════════════════════════════════════════════════════════
    @PostMapping("/register")
    public String processRegister(
            @RequestParam String email,
            @RequestParam String password,
            @RequestParam String firstName,
            @RequestParam String lastName,
            @RequestParam String gender,
            @RequestParam Integer age,
            @RequestParam String profession,
            @RequestParam String education,
            @RequestParam String skills,
            @RequestParam(value = "profileImage", required = false) MultipartFile file,
            Model model) {

        // 1. Email format
        if (!email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,6}$")) {
            model.addAttribute("error", "Please enter a valid email address format.");
            return "register";
        }

        // 2. Block fake/disposable emails
        if (!isEmailAllowed(email)) {
            model.addAttribute("error",
                "Disposable or unrecognized email addresses are not allowed. " +
                "Please use Gmail, Outlook, Yahoo, or your institutional email.");
            return "register";
        }

        // 3. Password strength
        if (!password.matches(
                "^(?=.*[0-9])(?=.*[!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>\\/?]).{8,}$")) {
            model.addAttribute("error",
                "Password must be at least 8 characters, contain one number, " +
                "and one special character.");
            return "register";
        }

        // 4. Duplicate email
        if (userRepository.findByEmail(email) != null) {
            model.addAttribute("error", "This email is already registered!");
            return "register";
        }

        // 5. Build user — DISABLED until email verified
        User user = new User();
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(password));
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setGender(gender);
        user.setAge(age);
        user.setProfession(profession);
        user.setEducation(education);
        user.setSkills(skills);
        user.setRole(email.equals("radhakrishnagandepalli@gmail.com")
            ? "ROLE_ADMIN" : "ROLE_USER");
        user.setAuthProvider("LOCAL");

        // ── KEY: account is NOT enabled yet ──────────────────
        user.setEnabled(false);

        // ── Generate unique verification token ────────────────
        String token = UUID.randomUUID().toString();
        user.setVerificationToken(token);

        // Profile picture
        try {
            if (file != null && !file.isEmpty()) {
                String base64Image = Base64.getEncoder().encodeToString(file.getBytes());
                user.setProfilePicture("data:" + file.getContentType() + ";base64," + base64Image);
            } else {
                if ("Male".equalsIgnoreCase(gender)) {
                    user.setProfilePicture(
                        "https://api.dicebear.com/8.x/adventurer/svg?seed=" + firstName +
                        "&hair=short16,short15");
                } else if ("Female".equalsIgnoreCase(gender)) {
                    user.setProfilePicture(
                        "https://api.dicebear.com/8.x/adventurer/svg?seed=" + firstName +
                        "&hair=long15,long16");
                } else {
                    user.setProfilePicture(
                        "https://ui-avatars.com/api/?name=" + firstName + "+" + lastName +
                        "&background=random");
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }

        userRepository.save(user);

        // ── Send verification email ───────────────────────────
        String verifyLink = baseUrl + "/verify-email?token=" + token;
        emailService.sendVerificationEmail(email, firstName, verifyLink);

        // ── Show "check your inbox" page ──────────────────────
        model.addAttribute("email", email);
        return "register-success";  // new page — see template below
    }

    // ══════════════════════════════════════════════════════════
    // VERIFY EMAIL — when user clicks link in their inbox
    // ══════════════════════════════════════════════════════════
    @GetMapping("/verify-email")
    public String verifyEmail(@RequestParam String token, Model model) {
        User user = userRepository.findByVerificationToken(token);

        if (user == null) {
            // Token not found — already used or invalid
            model.addAttribute("message", "Invalid or expired verification link.");
            model.addAttribute("success", false);
            return "verify-result";
        }

        if (user.isEnabled()) {
            // Already verified
            model.addAttribute("message", "Your email is already verified. Please login.");
            model.addAttribute("success", true);
            return "verify-result";
        }

        // ── Activate the account ──────────────────────────────
        user.setEnabled(true);
        user.setVerificationToken(null);  // clear token — one-time use
        userRepository.save(user);

        model.addAttribute("message",
            "Email verified successfully! Your account is now active.");
        model.addAttribute("firstName", user.getFirstName());
        model.addAttribute("success", true);
        return "verify-result";
    }

    // ══════════════════════════════════════════════════════════
    // RESEND VERIFICATION EMAIL
    // ══════════════════════════════════════════════════════════
    @PostMapping("/resend-verification")
    public String resendVerification(@RequestParam String email, Model model) {
        User user = userRepository.findByEmail(email);

        if (user == null) {
            model.addAttribute("error", "No account found with this email.");
            model.addAttribute("email", email);
            return "register-success";
        }

        if (user.isEnabled()) {
            model.addAttribute("alreadyVerified", true);
            model.addAttribute("email", email);
            return "register-success";
        }

        // Generate a new token and resend
        String newToken = UUID.randomUUID().toString();
        user.setVerificationToken(newToken);
        userRepository.save(user);

        String verifyLink = baseUrl + "/verify-email?token=" + newToken;
        emailService.sendVerificationEmail(email, user.getFirstName(), verifyLink);

        model.addAttribute("resent", true);
        model.addAttribute("email", email);
        return "register-success";
    }

    // ══════════════════════════════════════════════════════════
    // FORGOT PASSWORD
    // ══════════════════════════════════════════════════════════
    @GetMapping("/forgot-password")
    public String forgotPassword() { return "forgot-password"; }

    @PostMapping("/forgot-password")
    public String processForgotPassword(@RequestParam String email, Model model) {
        User user = userRepository.findByEmail(email);

        if (user == null) {
            model.addAttribute("error", "No account found with this email address.");
            return "forgot-password";
        }
        if ("GITHUB".equals(user.getAuthProvider())) {
            model.addAttribute("error",
                "This account uses GitHub Login. Please sign in with GitHub instead.");
            return "forgot-password";
        }
        if ("GOOGLE".equals(user.getAuthProvider())) {
            model.addAttribute("error",
                "This account uses Google Login. Please sign in with Google instead.");
            return "forgot-password";
        }
        if (!user.isEnabled()) {
            model.addAttribute("error",
                "Please verify your email address first before resetting your password.");
            return "forgot-password";
        }

        otpRepository.deleteByEmail(email);
        String otp = otpService.generateOtp(email);
        emailService.sendOtp(email, otp);

        model.addAttribute("email", email);
        return "reset-password";
    }

    // ══════════════════════════════════════════════════════════
    // RESET PASSWORD
    // ══════════════════════════════════════════════════════════
    @PostMapping("/reset-password")
    public String resetPassword(
            @RequestParam String email,
            @RequestParam String otp,
            @RequestParam String newPassword,
            Model model) {

        if (!newPassword.matches(
                "^(?=.*[0-9])(?=.*[!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>\\/?]).{8,}$")) {
            model.addAttribute("error",
                "New password must be at least 8 characters, " +
                "contain one number and one special character.");
            model.addAttribute("email", email);
            return "reset-password";
        }

        Otp savedOtp = otpRepository.findTopByEmailOrderByIdDesc(email);
        if (savedOtp != null && savedOtp.getOtp().equals(otp)) {
            User user = userRepository.findByEmail(email);
            user.setPassword(passwordEncoder.encode(newPassword));
            userRepository.save(user);
            otpService.deleteOldOtp(email);
            return "redirect:/login?resetSuccess";
        }

        model.addAttribute("error", "Invalid OTP. Please try again.");
        model.addAttribute("email", email);
        return "reset-password";
    }

    // ══════════════════════════════════════════════════════════
    // COMPLETE PROFILE (OAuth users — Google / GitHub)
    // ══════════════════════════════════════════════════════════
    @PostMapping("/complete-profile")
    public String completeProfile(
            @RequestParam String firstName,
            @RequestParam String lastName,
            @RequestParam String gender,
            @RequestParam Integer age,
            @RequestParam String profession,
            @RequestParam String education,
            @RequestParam String skills,
            Principal principal,
            Model model) {

        if (profession == null || profession.trim().isEmpty()
                || skills == null || skills.trim().isEmpty() || age == null) {
            return "redirect:/dashboard?error=MissingFields";
        }

        User user = userRepository.findByEmail(principal.getName());
        if (user != null) {
            user.setFirstName(firstName);
            user.setLastName(lastName);
            user.setGender(gender);
            user.setAge(age);
            user.setProfession(profession);
            user.setEducation(education);
            user.setSkills(skills);

            // Keep Google's real photo if they have one
            if (user.getProfilePicture() == null
                    || user.getProfilePicture().contains("dicebear")
                    || user.getProfilePicture().contains("ui-avatars")) {
                if ("Male".equalsIgnoreCase(gender)) {
                    user.setProfilePicture(
                        "https://api.dicebear.com/8.x/adventurer/svg?seed=" + firstName +
                        "&hair=short16,short15");
                } else if ("Female".equalsIgnoreCase(gender)) {
                    user.setProfilePicture(
                        "https://api.dicebear.com/8.x/adventurer/svg?seed=" + firstName +
                        "&hair=long15,long16");
                } else {
                    user.setProfilePicture(
                        "https://ui-avatars.com/api/?name=" + firstName + "+" + lastName +
                        "&background=random");
                }
            }
            userRepository.save(user);
        }
        return "redirect:/dashboard?profileUpdated=true";
    }

    // ══════════════════════════════════════════════════════════
    // DASHBOARD
    // ══════════════════════════════════════════════════════════
    @GetMapping("/dashboard")
    public String viewDashboard(Model model, Principal principal) {
        String email = principal.getName();
        User user = userRepository.findByEmail(email);
        if (user == null) return "redirect:/logout";
        if ("ROLE_ADMIN".equals(user.getRole())) return "redirect:/admin";
        model.addAttribute("user", user);
        model.addAttribute("title", "Cloud Dashboard");
        model.addAttribute("content", "dashboard");
        return "layout";
    }

    // ══════════════════════════════════════════════════════════
    // ADMIN PANEL
    // ══════════════════════════════════════════════════════════
    @GetMapping("/admin")
    public String viewAdmin(Model model, Principal principal) {
        User admin = userRepository.findByEmail(principal.getName());
        if (admin == null) return "redirect:/logout";

        model.addAttribute("requests",
            fileRequestRepository.findByStatus("PENDING").stream()
                .filter(r -> !Boolean.TRUE.equals(r.getUploadedByUser()))
                .toList());
        model.addAttribute("uploadRequests",
            fileRequestRepository.findByStatus("PENDING").stream()
                .filter(r -> Boolean.TRUE.equals(r.getUploadedByUser()))
                .toList());
        model.addAttribute("s3Files", s3Service.listFilesInFolder("admin/"));
        model.addAttribute("user", admin);
        model.addAttribute("title", "Admin Panel");
        model.addAttribute("content", "admin");
        return "layout";
    }
}