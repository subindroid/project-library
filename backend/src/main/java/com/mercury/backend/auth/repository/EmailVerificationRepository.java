package com.mercury.backend.auth.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.auth.domain.EmailVerification;
import com.mercury.backend.auth.domain.VerificationPurpose;

public interface EmailVerificationRepository extends JpaRepository<EmailVerification, Long> {

    // (email, purpose)는 UQ라 많아야 한 줄
    Optional<EmailVerification> findByEmailAndPurpose(String email, VerificationPurpose purpose);
}