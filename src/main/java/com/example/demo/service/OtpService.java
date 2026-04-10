package com.example.demo.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.demo.entity.Otp;
import com.example.demo.repository.OtpRepository;

@Service
public class OtpService {

    @Autowired
    private OtpRepository otpRepository;

    public String generateOtp(String email) {
        String otp = String.valueOf((int)(Math.random() * 900000) + 100000);

        Otp otpEntity = new Otp();
        otpEntity.setEmail(email);
        otpEntity.setOtp(otp);

        otpRepository.save(otpEntity);

        return otp;
    }

    // ✅ FIX: Add Transactional for delete
    @Transactional
    public void deleteOldOtp(String email) {
        otpRepository.deleteByEmail(email);
    }
}