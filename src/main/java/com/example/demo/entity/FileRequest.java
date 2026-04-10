package com.example.demo.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "file_requests")
public class FileRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String username;       // email of user who made request
    private String filename;       // S3 key of the file
    private String status;         // PENDING / APPROVED / REJECTED

    // NEW: Is this a user-uploaded file waiting for admin approval?
    private Boolean uploadedByUser = false;

    // NEW: S3 key where user's uploaded file is temporarily stored
    private String tempS3Key;

    // Getters & Setters
    public Long getId() { return id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getFilename() { return filename; }
    public void setFilename(String filename) { this.filename = filename; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Boolean getUploadedByUser() { return uploadedByUser; }
    public void setUploadedByUser(Boolean uploadedByUser) { this.uploadedByUser = uploadedByUser; }

    public String getTempS3Key() { return tempS3Key; }
    public void setTempS3Key(String tempS3Key) { this.tempS3Key = tempS3Key; }
}