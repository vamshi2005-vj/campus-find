package com.campusfind.controller;

import com.campusfind.dto.AuthDtos.*;
import com.campusfind.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/request-registration-otp")
    public MessageResponse requestRegistrationOtp(@Valid @RequestBody RegisterRequest request) {
        return auth.requestRegistrationOtp(request);
    }

    @PostMapping("/verify-registration-otp")
    public MessageResponse verifyRegistrationOtp(@Valid @RequestBody OtpVerificationRequest request) {
        return auth.verifyRegistrationOtp(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) { return auth.login(request); }

    @PostMapping("/request-login-otp")
    public MessageResponse requestLoginOtp(@Valid @RequestBody EmailRequest request) {
        return auth.requestLoginOtp(request);
    }

    @PostMapping("/login-otp")
    public AuthResponse loginWithOtp(@Valid @RequestBody OtpLoginRequest request) {
        return auth.loginWithOtp(request);
    }

    @PostMapping("/forgot-password")
    public MessageResponse forgotPassword(@Valid @RequestBody EmailRequest request) {
        return auth.requestPasswordReset(request);
    }

    @PostMapping("/reset-password")
    public MessageResponse resetPassword(@Valid @RequestBody PasswordResetRequest request) {
        return auth.resetPassword(request);
    }
}
