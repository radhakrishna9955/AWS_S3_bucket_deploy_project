package com.example.demo.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.example.demo.entity.FileRequest;

public interface FileRequestRepository extends JpaRepository<FileRequest, Long> {
    List<FileRequest> findByStatus(String status);
    List<FileRequest> findByUsername(String username);
    List<FileRequest> findByUsernameAndStatus(String username, String status);
    boolean existsByUsernameAndFilenameAndStatus(String username, String filename, String status);
}