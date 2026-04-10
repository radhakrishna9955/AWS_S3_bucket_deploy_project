package com.example.demo.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import jakarta.mail.internet.MimeMessage;

@Service
public class EmailService {

    @Autowired
    private JavaMailSender mailSender;

    @Value("${admin.email}")
    private String adminEmail;

    @Value("${app.base-url}")
    private String baseUrl;

    // ── OTP Email ─────────────────────────────────────────────
    public void sendOtp(String email, String otp) {
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:500px;margin:auto;border:1px solid #e0e0e0;border-radius:10px;overflow:hidden;">
              <div style="background:#1a237e;padding:24px;text-align:center;">
                <h2 style="color:white;margin:0;">☁️ Cloud Resource Portal</h2>
              </div>
              <div style="padding:30px;">
                <h3>Your OTP Code</h3>
                <p style="font-size:36px;font-weight:bold;color:#1a237e;letter-spacing:8px;">%s</p>
                <p style="color:#666;">This OTP is valid for 10 minutes. Do not share it with anyone.</p>
              </div>
            </div>
            """.formatted(otp);
        sendHtml(email, "🔐 Your OTP - Cloud Resource Portal", html);
    }

    // ── Notify Admin: User Requested a File ──────────────────
    public void sendFileRequestToAdmin(String requestId, String userEmail, String filename) {
        String approveLink = baseUrl + "/admin/approve?id=" + requestId;
        String rejectLink  = baseUrl + "/admin/reject?id="  + requestId;
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:auto;border:1px solid #e0e0e0;border-radius:10px;overflow:hidden;">
              <div style="background:#1a237e;padding:24px;text-align:center;">
                <h2 style="color:white;margin:0;">📁 New File Download Request</h2>
              </div>
              <div style="padding:30px;">
                <p><strong>User:</strong> %s</p>
                <p><strong>Requested File:</strong> %s</p>
                <div style="margin-top:30px;text-align:center;">
                  <a href="%s" style="background:#2e7d32;color:white;padding:12px 30px;border-radius:6px;text-decoration:none;margin-right:16px;font-weight:bold;">✅ Approve</a>
                  <a href="%s" style="background:#c62828;color:white;padding:12px 30px;border-radius:6px;text-decoration:none;font-weight:bold;">❌ Reject</a>
                </div>
              </div>
            </div>
            """.formatted(userEmail, filename, approveLink, rejectLink);
        sendHtml(adminEmail, "📥 File Request: " + filename, html);
    }

    // ── Notify User: Request Approved — send presigned URL ───
    public void sendApprovalWithDownloadLink(String userEmail, String filename, String presignedUrl) {
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:auto;border:1px solid #e0e0e0;border-radius:10px;overflow:hidden;">
              <div style="background:#1b5e20;padding:24px;text-align:center;">
                <h2 style="color:white;margin:0;">✅ Your Request Was Approved!</h2>
              </div>
              <div style="padding:30px;">
                <p>Your request for <strong>%s</strong> has been <strong style="color:green;">approved</strong>.</p>
                <p>Click the button below to download your file. This link expires in <strong>15 minutes</strong>.</p>
                <div style="text-align:center;margin-top:30px;">
                  <a href="%s" style="background:#1565c0;color:white;padding:14px 40px;border-radius:8px;text-decoration:none;font-size:16px;font-weight:bold;">⬇️ Download File</a>
                </div>
                <p style="color:#999;font-size:12px;margin-top:20px;">Security Note: This is a one-time secure link. Do not share it.</p>
              </div>
            </div>
            """.formatted(filename, presignedUrl);
        sendHtml(userEmail, "✅ Download Ready: " + filename, html);
    }

    // ── Notify User: Request Rejected ────────────────────────
    public void sendRejectionEmail(String userEmail, String filename) {
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:auto;border:1px solid #e0e0e0;border-radius:10px;overflow:hidden;">
              <div style="background:#b71c1c;padding:24px;text-align:center;">
                <h2 style="color:white;margin:0;">❌ Request Rejected</h2>
              </div>
              <div style="padding:30px;">
                <p>Your request for <strong>%s</strong> has been <strong style="color:red;">rejected</strong> by the admin.</p>
                <p>If you believe this is a mistake, please contact the administrator.</p>
              </div>
            </div>
            """.formatted(filename);
        sendHtml(userEmail, "❌ Request Rejected: " + filename, html);
    }

    // ── Notify Admin: User Uploaded a File ───────────────────
    public void sendUserUploadNotification(String requestId, String userEmail, String filename) {
        String approveLink = baseUrl + "/admin/approve-upload?id=" + requestId;
        String rejectLink  = baseUrl + "/admin/reject-upload?id="  + requestId;
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:600px;margin:auto;border:1px solid #e0e0e0;border-radius:10px;overflow:hidden;">
              <div style="background:#4a148c;padding:24px;text-align:center;">
                <h2 style="color:white;margin:0;">📤 User Upload Request</h2>
              </div>
              <div style="padding:30px;">
                <p><strong>User:</strong> %s wants to upload a file.</p>
                <p><strong>Filename:</strong> %s</p>
                <div style="margin-top:30px;text-align:center;">
                  <a href="%s" style="background:#2e7d32;color:white;padding:12px 30px;border-radius:6px;text-decoration:none;margin-right:16px;font-weight:bold;">✅ Accept & Move to Admin Folder</a>
                  <a href="%s" style="background:#c62828;color:white;padding:12px 30px;border-radius:6px;text-decoration:none;font-weight:bold;">❌ Reject & Delete</a>
                </div>
              </div>
            </div>
            """.formatted(userEmail, filename, approveLink, rejectLink);
        sendHtml(adminEmail, "📤 Upload Request from " + userEmail, html);
    }

    // ── Internal HTML sender ──────────────────────────────────
    private void sendHtml(String to, String subject, String html) {
        try {
            MimeMessage msg = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(msg, true, "UTF-8");
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);
            mailSender.send(msg);
        } catch (Exception e) {
            System.err.println("Email send failed: " + e.getMessage());
        }
    }
 // ADD THIS METHOD to your existing EmailService.java
 // (keep all your existing methods — just add this one)

 public void sendVerificationEmail(String toEmail, String firstName, String verifyLink) {
     String html = """
         <div style="font-family:Arial,sans-serif;max-width:600px;margin:auto;
                     border:1px solid #e0e0e0;border-radius:12px;overflow:hidden;">

           <!-- Header -->
           <div style="background:linear-gradient(135deg,#1a237e,#283593);
                       padding:32px;text-align:center;">
             <h1 style="color:white;margin:0;font-size:1.6rem;">
               ☁️ Cloud Resource Portal
             </h1>
             <p style="color:rgba(255,255,255,0.7);margin:8px 0 0;">
               Email Verification Required
             </p>
           </div>

           <!-- Body -->
           <div style="padding:36px 32px;background:#ffffff;">
             <h2 style="color:#1a237e;margin-top:0;">
               Hi %s 👋
             </h2>
             <p style="color:#555;font-size:1rem;line-height:1.6;">
               Thank you for registering! To complete your account setup and
               start using the portal, please verify your email address by
               clicking the button below.
             </p>

             <!-- Big verify button -->
             <div style="text-align:center;margin:36px 0;">
               <a href="%s"
                  style="background:linear-gradient(135deg,#1565c0,#0d47a1);
                         color:white;padding:16px 48px;border-radius:8px;
                         text-decoration:none;font-size:1.1rem;font-weight:bold;
                         box-shadow:0 4px 15px rgba(21,101,192,0.4);
                         display:inline-block;">
                 ✅ Verify My Email Address
               </a>
             </div>

             <p style="color:#888;font-size:0.85rem;line-height:1.6;">
               If the button doesn't work, copy and paste this link into your browser:
             </p>
             <p style="background:#f5f5f5;padding:12px;border-radius:6px;
                       word-break:break-all;font-size:0.8rem;color:#1565c0;">
               %s
             </p>

             <hr style="border:none;border-top:1px solid #eee;margin:24px 0;">

             <p style="color:#aaa;font-size:0.8rem;text-align:center;">
               🔒 This link is valid for <strong>24 hours</strong>.
               If you did not create this account, you can safely ignore this email.
             </p>
           </div>

           <!-- Footer -->
           <div style="background:#f8f9fa;padding:16px;text-align:center;">
             <p style="color:#bbb;font-size:0.75rem;margin:0;">
               © 2025 Cloud Resource Portal. All rights reserved.
             </p>
           </div>
         </div>
         """.formatted(firstName, verifyLink, verifyLink);

     sendHtml(toEmail, "✅ Verify Your Email — Cloud Resource Portal", html);
 }
}