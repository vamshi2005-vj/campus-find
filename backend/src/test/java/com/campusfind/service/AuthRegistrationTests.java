package com.campusfind.service;

import com.campusfind.config.JwtService;
import com.campusfind.dto.AuthDtos.OtpVerificationRequest;
import com.campusfind.dto.AuthDtos.RegisterRequest;
import com.campusfind.entity.PendingRegistration;
import com.campusfind.entity.User;
import com.campusfind.entity.UserRole;
import com.campusfind.repository.PendingRegistrationRepository;
import com.campusfind.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AuthRegistrationTests {
    private UserRepository users;
    private PendingRegistrationRepository pendingRegistrations;
    private PasswordEncoder passwords;
    private JwtService jwtService;
    private OtpEmailService emailService;
    private AuthService auth;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        pendingRegistrations = mock(PendingRegistrationRepository.class);
        passwords = mock(PasswordEncoder.class);
        jwtService = mock(JwtService.class);
        emailService = mock(OtpEmailService.class);
        auth = new AuthService(users, pendingRegistrations, passwords, jwtService, emailService, "");
    }

    @Test
    void registrationRequestStoresHashesAndEmailsVerificationCode() {
        when(users.findByEmail("student@example.edu")).thenReturn(Optional.empty());
        when(pendingRegistrations.findByEmail("student@example.edu")).thenReturn(Optional.empty());
        when(passwords.encode(anyString())).thenAnswer(invocation -> "hashed:" + invocation.getArgument(0));

        auth.requestRegistrationOtp(registrationRequest());

        var pendingCaptor = org.mockito.ArgumentCaptor.forClass(PendingRegistration.class);
        verify(pendingRegistrations).save(pendingCaptor.capture());
        PendingRegistration pending = pendingCaptor.getValue();
        assertEquals("hashed:LongSecurePassword", pending.getPasswordHash());
        assertTrue(pending.getRegistrationOtpHash().startsWith("hashed:"));
        assertNotNull(pending.getRegistrationOtpExpiresAt());
        verify(emailService).sendOtp(eq("student@example.edu"), eq("Campus Student"),
                eq("email verification"), argThat(code -> code.matches("\\d{6}")));
    }

    @Test
    void verificationCreatesAccountAndReturnsJwt() {
        var pending = pendingRegistration();
        when(pendingRegistrations.findByEmail("student@example.edu")).thenReturn(Optional.of(pending));
        when(passwords.matches("123456", "hashed-otp")).thenReturn(true);
        when(users.findByEmail("student@example.edu")).thenReturn(Optional.empty());
        when(jwtService.generateToken("student@example.edu", UserRole.STUDENT.name())).thenReturn("jwt-token");

        var result = auth.verifyRegistrationOtp(new OtpVerificationRequest("student@example.edu", "123456"));

        assertEquals("jwt-token", result.accessToken());
        assertEquals("student@example.edu", result.user().email());
        var userCaptor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(users).save(userCaptor.capture());
        assertEquals("student@example.edu", userCaptor.getValue().getEmail());
        assertEquals("hashed-password", userCaptor.getValue().getPasswordHash());
        assertTrue(userCaptor.getValue().isActive());
        verify(pendingRegistrations).delete(pending);
        verify(jwtService).generateToken("student@example.edu", UserRole.STUDENT.name());
    }

    @Test
    void mismatchedPasswordsAreRejectedBeforeSendingVerificationEmail() {
        RegisterRequest request = new RegisterRequest(
                "Campus Student", "student@example.edu", "LongSecurePassword", "DifferentPassword", null);

        assertThrows(IllegalArgumentException.class, () -> auth.requestRegistrationOtp(request));

        verify(emailService).requireConfigured();
        verifyNoInteractions(users, pendingRegistrations);
        verify(emailService, never()).sendOtp(anyString(), anyString(), anyString(), anyString());
    }

    private RegisterRequest registrationRequest() {
        return new RegisterRequest(
                "Campus Student", "Student@Example.edu", "LongSecurePassword", "LongSecurePassword", null);
    }

    private PendingRegistration pendingRegistration() {
        var pending = new PendingRegistration();
        pending.setEmail("student@example.edu");
        pending.setFullName("Campus Student");
        pending.setPasswordHash("hashed-password");
        pending.setRegistrationOtpHash("hashed-otp");
        pending.setRegistrationOtpExpiresAt(Instant.now().plusSeconds(120));
        return pending;
    }
}
