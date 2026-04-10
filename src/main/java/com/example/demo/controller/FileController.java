package com.example.demo.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.demo.entity.FileRequest;
import com.example.demo.entity.User;
import com.example.demo.repository.FileRequestRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.EmailService;
import com.example.demo.service.S3Service;

@Controller
public class FileController {

    @Autowired private S3Service s3Service;
    @Autowired private FileRequestRepository fileRequestRepo;
    @Autowired private UserRepository userRepository;
    @Autowired private EmailService emailService;

    @Value("${admin.email}")
    private String adminEmail;

    // ════════════════════════════════════════
    // USER: View files available for request
    // ════════════════════════════════════════
    @GetMapping("/files")
    public String listAvailableFiles(Model model, Principal principal) {
        User user = userRepository.findByEmail(principal.getName());
        List<String> files = s3Service.listFilesInFolder("admin/");
        List<FileRequest> myRequests = fileRequestRepo.findByUsername(principal.getName());

        model.addAttribute("user", user);
        model.addAttribute("files", files);
        model.addAttribute("myRequests", myRequests);
        model.addAttribute("title", "Available Files");
        model.addAttribute("content", "files");
        return "layout";
    }

    // ════════════════════════════════════════
    // USER: Request a file from admin
    // ════════════════════════════════════════
    @PostMapping("/request-file")
    public String requestFile(@RequestParam String filename,
                              Principal principal,
                              RedirectAttributes ra) {

        String email = principal.getName();

        // Prevent duplicate pending requests
        if (fileRequestRepo.existsByUsernameAndFilenameAndStatus(email, filename, "PENDING")) {
            ra.addFlashAttribute("error", "You already have a pending request for this file.");
            return "redirect:/files";
        }

        FileRequest req = new FileRequest();
        req.setUsername(email);
        req.setFilename(filename);
        req.setStatus("PENDING");
        req.setUploadedByUser(false);
        FileRequest saved = fileRequestRepo.save(req);

        // Email admin with approve/reject buttons
        emailService.sendFileRequestToAdmin(
            String.valueOf(saved.getId()), email, filename);

        ra.addFlashAttribute("success", "Request sent! You'll receive an email when approved.");
        return "redirect:/files";
    }

    // ════════════════════════════════════════
    // USER: Upload file (goes to pending folder)
    // ════════════════════════════════════════
    @PostMapping("/user/upload")
    public String userUploadFile(@RequestParam MultipartFile file,
                                 Principal principal,
                                 RedirectAttributes ra) {
        String email = principal.getName();
        try {
            String tempKey = s3Service.uploadUserFile(file, email);

            FileRequest req = new FileRequest();
            req.setUsername(email);
            req.setFilename(file.getOriginalFilename());
            req.setStatus("PENDING");
            req.setUploadedByUser(true);
            req.setTempS3Key(tempKey);
            FileRequest saved = fileRequestRepo.save(req);

            emailService.sendUserUploadNotification(
                String.valueOf(saved.getId()), email, file.getOriginalFilename());

            ra.addFlashAttribute("success", "File submitted for admin approval!");
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Upload failed: " + e.getMessage());
        }
        return "redirect:/files";
    }

    // ════════════════════════════════════════
    // ADMIN: Upload file to admin/ folder
    // ════════════════════════════════════════
    @PostMapping("/admin/upload")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public String adminUpload(@RequestParam MultipartFile file,
                              RedirectAttributes ra) {
        try {
            s3Service.uploadFile(file, "admin/");
            ra.addFlashAttribute("success", "File uploaded successfully to S3!");
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Upload failed: " + e.getMessage());
        }
        return "redirect:/admin";
    }

    // ════════════════════════════════════════
    // ADMIN: Approve download request
    // ════════════════════════════════════════
    @GetMapping("/admin/approve")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public String approveRequest(@RequestParam Long id, RedirectAttributes ra) {
        FileRequest req = fileRequestRepo.findById(id).orElse(null);
        if (req == null) { ra.addFlashAttribute("error", "Request not found."); return "redirect:/admin"; }

        req.setStatus("APPROVED");
        fileRequestRepo.save(req);

        String presignedUrl = s3Service.generatePresignedUrl(req.getFilename());
        emailService.sendApprovalWithDownloadLink(req.getUsername(), req.getFilename(), presignedUrl);

        ra.addFlashAttribute("success", "Approved! Download link sent to " + req.getUsername());
        return "redirect:/admin";
    }

    // ════════════════════════════════════════
    // ADMIN: Reject download request
    // ════════════════════════════════════════
    @GetMapping("/admin/reject")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public String rejectRequest(@RequestParam Long id, RedirectAttributes ra) {
        FileRequest req = fileRequestRepo.findById(id).orElse(null);
        if (req == null) { ra.addFlashAttribute("error", "Request not found."); return "redirect:/admin"; }

        req.setStatus("REJECTED");
        fileRequestRepo.save(req);
        emailService.sendRejectionEmail(req.getUsername(), req.getFilename());

        ra.addFlashAttribute("success", "Request rejected.");
        return "redirect:/admin";
    }

    // ════════════════════════════════════════
    // ADMIN: Approve user upload (move to admin/)
    // ════════════════════════════════════════
    @GetMapping("/admin/approve-upload")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public String approveUpload(@RequestParam Long id, RedirectAttributes ra) {
        FileRequest req = fileRequestRepo.findById(id).orElse(null);
        if (req == null) { ra.addFlashAttribute("error", "Request not found."); return "redirect:/admin"; }

        // Move from pending-uploads/ to admin/
        String newKey = s3Service.moveFile(req.getTempS3Key(), "admin/");
        req.setFilename(newKey);
        req.setStatus("APPROVED");
        req.setTempS3Key(null);
        fileRequestRepo.save(req);

        ra.addFlashAttribute("success", "Upload approved and moved to admin folder!");
        return "redirect:/admin";
    }

    // ════════════════════════════════════════
    // ADMIN: Reject user upload (delete from S3)
    // ════════════════════════════════════════
    @GetMapping("/admin/reject-upload")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public String rejectUpload(@RequestParam Long id, RedirectAttributes ra) {
        FileRequest req = fileRequestRepo.findById(id).orElse(null);
        if (req == null) { ra.addFlashAttribute("error", "Request not found."); return "redirect:/admin"; }

        s3Service.deleteFile(req.getTempS3Key());
        req.setStatus("REJECTED");
        req.setTempS3Key(null);
        fileRequestRepo.save(req);
        emailService.sendRejectionEmail(req.getUsername(), req.getFilename());

        ra.addFlashAttribute("success", "Upload rejected and file deleted from S3.");
        return "redirect:/admin";
    }

    // ════════════════════════════════════════
    // ADMIN: Delete a file from S3
    // ════════════════════════════════════════
    @PostMapping("/admin/delete")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public String deleteFile(@RequestParam String key, RedirectAttributes ra) {
        s3Service.deleteFile(key);
        ra.addFlashAttribute("success", "File deleted from S3.");
        return "redirect:/admin";
    }
}