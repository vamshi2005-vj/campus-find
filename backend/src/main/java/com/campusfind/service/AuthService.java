package com.campusfind.service;

import com.campusfind.config.JwtService;
import com.campusfind.dto.AuthDtos.*;
import com.campusfind.entity.PendingRegistration;
import com.campusfind.entity.User;
import com.campusfind.entity.UserRole;
import com.campusfind.repository.PendingRegistrationRepository;
import com.campusfind.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;

@Service
public class AuthService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Duration OTP_LIFETIME = Duration.ofMinutes(10);
    private static final Duration OTP_RESEND_DELAY = Duration.ofSeconds(60);
    private static final int MAX_OTP_ATTEMPTS = 5;

    private final UserRepository users;
    private final PendingRegistrationRepository pendingRegistrations;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final OtpEmailService emailService;
    private final String allowedDomain;

    public AuthService(UserRepository users, PendingRegistrationRepository pendingRegistrations,
                       PasswordEncoder passwordEncoder, JwtService jwtService,
                       OtpEmailService emailService,
                       @Value("${campusfind.allowed-email-domain:}") String allowedDomain) {
        this.users = users;
        this.pendingRegistrations = pendingRegistrations;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.emailService = emailService;
        this.allowedDomain = allowedDomain == null ? "" : allowedDomain.trim();
    }

    public MessageResponse requestRegistrationOtp(RegisterRequest request) {
        emailService.requireConfigured();
        if (!request.password().equals(request.confirmPassword())) {
            throw new IllegalArgumentException("Passwords do not match");
        }
        String email = normalizeEmail(request.email());
        if (!allowedDomain.isBlank() && !email.endsWith("@" + allowedDomain)) {
            throw new IllegalArgumentException("Email domain is not allowed");
        }
        if (users.findByEmail(email).isPresent()) {
            throw new IllegalArgumentException("Email already registered");
        }

        var pending = pendingRegistrations.findByEmail(email).orElseGet(PendingRegistration::new);
        if (isCoolingDown(pending.getRegistrationOtpLastSentAt())) {
            return registrationOtpRequestedMessage();
        }

        pending.setEmail(email);
        pending.setFullName(request.fullName().trim());
        pending.setPasswordHash(passwordEncoder.encode(request.password()));
        pending.setRollNumber(blankToNull(request.rollNumber()));
        String otp = generateOtp();
        pending.setRegistrationOtpHash(passwordEncoder.encode(otp));
        pending.setRegistrationOtpExpiresAt(Instant.now().plus(OTP_LIFETIME));
        pending.setRegistrationOtpLastSentAt(Instant.now());
        pending.setRegistrationOtpFailedAttempts(0);
        pendingRegistrations.save(pending);
        try {
            emailService.sendOtp(email, pending.getFullName(), "email verification", otp);
        } catch (RuntimeException exception) {
            pendingRegistrations.delete(pending);
            throw exception;
        }
        return registrationOtpRequestedMessage();
    }

    public MessageResponse verifyRegistrationOtp(OtpVerificationRequest request) {
        String email = normalizeEmail(request.email());
        var pending = pendingRegistrations.findByEmail(email).orElseThrow(this::invalidRegistrationOtp);
        if (!isValidOtp(request.otp(), pending.getRegistrationOtpHash(),
                pending.getRegistrationOtpExpiresAt(), pending.getRegistrationOtpFailedAttempts())) {
            pending.setRegistrationOtpFailedAttempts(pending.getRegistrationOtpFailedAttempts() + 1);
            if (pending.getRegistrationOtpFailedAttempts() >= MAX_OTP_ATTEMPTS ||
                    pending.getRegistrationOtpExpiresAt() == null ||
                    Instant.now().isAfter(pending.getRegistrationOtpExpiresAt())) {
                pending.setRegistrationOtpHash(null);
                pending.setRegistrationOtpExpiresAt(null);
            }
            pendingRegistrations.save(pending);
            throw invalidRegistrationOtp();
        }
        if (users.findByEmail(email).isPresent()) {
            throw new IllegalArgumentException("Email already registered");
        }
        String rollNumber = blankToNull(pending.getRollNumber());
        if (rollNumber != null && users.findByRollNumber(rollNumber).isPresent()) {
            throw new IllegalArgumentException("Roll number already registered");
        }

        var user = new User();
        user.setFullName(pending.getFullName());
        user.setEmail(email);
        user.setPasswordHash(pending.getPasswordHash());
        user.setRollNumber(rollNumber);
        user.setRole(UserRole.STUDENT);
        users.save(user);
        pendingRegistrations.delete(pending);
        return new MessageResponse("Email verified and account created. Please sign in.");
    }

    public AuthResponse login(LoginRequest request) {
        var user = users.findByEmail(request.email().trim().toLowerCase())
                .orElseThrow(() -> new IllegalArgumentException("Invalid credentials"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash()))
            throw new IllegalArgumentException("Invalid credentials");
        if (!user.isActive()) throw new IllegalArgumentException("Account is inactive");
        return createAuthResponse(user);
    }

    public MessageResponse requestLoginOtp(EmailRequest request) {
        emailService.requireConfigured();
        String email = normalizeEmail(request.email());
        var user = users.findByEmail(email).orElse(null);
        if (user == null || !user.isActive()) return otpRequestedMessage();
        if (isCoolingDown(user.getLoginOtpLastSentAt())) return otpRequestedMessage();

        String otp = generateOtp();
        user.setLoginOtpHash(passwordEncoder.encode(otp));
        user.setLoginOtpExpiresAt(Instant.now().plus(OTP_LIFETIME));
        user.setLoginOtpLastSentAt(Instant.now());
        user.setLoginOtpFailedAttempts(0);
        users.save(user);
        try {
            emailService.sendOtp(user.getEmail(), user.getFullName(), "Sign-in", otp);
        } catch (RuntimeException exception) {
            user.setLoginOtpHash(null);
            user.setLoginOtpExpiresAt(null);
            user.setLoginOtpLastSentAt(null);
            users.save(user);
            throw exception;
        }
        return otpRequestedMessage();
    }

    public AuthResponse loginWithOtp(OtpLoginRequest request) {
        var user = users.findByEmail(normalizeEmail(request.email())).orElse(null);
        if (user == null || !user.isActive()) throw invalidOtp();
        if (!isValidOtp(request.otp(), user.getLoginOtpHash(), user.getLoginOtpExpiresAt(),
                user.getLoginOtpFailedAttempts())) {
            user.setLoginOtpFailedAttempts(user.getLoginOtpFailedAttempts() + 1);
            if (user.getLoginOtpFailedAttempts() >= MAX_OTP_ATTEMPTS ||
                    user.getLoginOtpExpiresAt() == null ||
                    Instant.now().isAfter(user.getLoginOtpExpiresAt())) {
                user.setLoginOtpHash(null);
                user.setLoginOtpExpiresAt(null);
            }
            users.save(user);
            throw invalidOtp();
        }
        clearLoginOtp(user);
        users.save(user);
        return createAuthResponse(user);
    }

    public MessageResponse requestPasswordReset(EmailRequest request) {
        emailService.requireConfigured();
        String email = normalizeEmail(request.email());
        var user = users.findByEmail(email).orElse(null);
        if (user == null || !user.isActive()) return passwordResetRequestedMessage();
        if (isCoolingDown(user.getPasswordResetOtpLastSentAt())) return passwordResetRequestedMessage();

        String otp = generateOtp();
        user.setPasswordResetOtpHash(passwordEncoder.encode(otp));
        user.setPasswordResetOtpExpiresAt(Instant.now().plus(OTP_LIFETIME));
        user.setPasswordResetOtpLastSentAt(Instant.now());
        user.setPasswordResetOtpFailedAttempts(0);
        users.save(user);
        try {
            emailService.sendOtp(user.getEmail(), user.getFullName(), "password reset", otp);
        } catch (RuntimeException exception) {
            user.setPasswordResetOtpHash(null);
            user.setPasswordResetOtpExpiresAt(null);
            user.setPasswordResetOtpLastSentAt(null);
            users.save(user);
            throw exception;
        }
        return passwordResetRequestedMessage();
    }

    public MessageResponse resetPassword(PasswordResetRequest request) {
        var user = users.findByEmail(normalizeEmail(request.email())).orElse(null);
        if (user == null || !user.isActive()) throw invalidOtp();
        if (!isValidOtp(request.otp(), user.getPasswordResetOtpHash(),
                user.getPasswordResetOtpExpiresAt(), user.getPasswordResetOtpFailedAttempts())) {
            user.setPasswordResetOtpFailedAttempts(user.getPasswordResetOtpFailedAttempts() + 1);
            if (user.getPasswordResetOtpFailedAttempts() >= MAX_OTP_ATTEMPTS ||
                    user.getPasswordResetOtpExpiresAt() == null ||
                    Instant.now().isAfter(user.getPasswordResetOtpExpiresAt())) {
                user.setPasswordResetOtpHash(null);
                user.setPasswordResetOtpExpiresAt(null);
            }
            users.save(user);
            throw invalidOtp();
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setPasswordResetOtpHash(null);
        user.setPasswordResetOtpExpiresAt(null);
        user.setPasswordResetOtpFailedAttempts(0);
        clearLoginOtp(user);
        users.save(user);
        return new MessageResponse("Password reset successfully. You can now sign in.");
    }

    private AuthResponse createAuthResponse(User user) {
        var profile = new UserProfile(user.getId(), user.getFullName(), user.getEmail(), user.getRollNumber(), user.getRole());
        return new AuthResponse(jwtService.generateToken(user.getEmail(), user.getRole().name()), profile);
    }

    private boolean isValidOtp(String otp, String hash, Instant expiresAt, int failedAttempts) {
        return failedAttempts < MAX_OTP_ATTEMPTS && hash != null && expiresAt != null &&
                Instant.now().isBefore(expiresAt) && passwordEncoder.matches(otp, hash);
    }

    private boolean isCoolingDown(Instant lastSentAt) {
        return lastSentAt != null && Instant.now().isBefore(lastSentAt.plus(OTP_RESEND_DELAY));
    }

    private String generateOtp() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }

    private void clearLoginOtp(User user) {
        user.setLoginOtpHash(null);
        user.setLoginOtpExpiresAt(null);
        user.setLoginOtpFailedAttempts(0);
    }

    private MessageResponse otpRequestedMessage() {
        return new MessageResponse("If an active account exists for that email, a sign-in code has been sent.");
    }

    private MessageResponse registrationOtpRequestedMessage() {
        return new MessageResponse("If the email is eligible, a verification code has been sent.");
    }

    private MessageResponse passwordResetRequestedMessage() {
        return new MessageResponse("If an active account exists for that email, a password reset code has been sent.");
    }

    private IllegalArgumentException invalidOtp() {
        return new IllegalArgumentException("Invalid or expired code. Request a new code and try again.");
    }

    private IllegalArgumentException invalidRegistrationOtp() {
        return new IllegalArgumentException("Invalid or expired verification code. Request a new code and try again.");
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
