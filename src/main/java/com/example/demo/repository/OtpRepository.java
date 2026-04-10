package com.example.demo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import com.example.demo.entity.Otp;

public interface OtpRepository extends JpaRepository<Otp, Long> {

    Otp findTopByEmailOrderByIdDesc(String email);

    @Transactional   // ✅ ADD HERE
    void deleteByEmail(String email);
}