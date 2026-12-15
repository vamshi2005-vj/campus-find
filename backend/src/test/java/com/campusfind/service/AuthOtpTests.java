package com.campusfind.service;

import com.campusfind.config.JwtService;
import com.campusfind.dto.AuthDtos.EmailRequest;
import com.campusfind.dto.AuthDtos.OtpLoginRequest;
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

class AuthOtpTests {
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
    void loginOtpRequestSendsCodeAndStoresOnlyItsHash() {
        var user = user();
        when(users.findByEmail("student@example.edu")).thenReturn(Optional.of(user));
        when(passwords.encode(anyString())).thenReturn("bcrypt-hash");

        auth.requestLoginOtp(new EmailRequest("Student@Example.edu"));

        assertEquals("bcrypt-hash", user.getLoginOtpHash());
        assertNotNull(user.getLoginOtpExpiresAt());
        assertEquals(0, user.getLoginOtpFailedAttempts());
        verify(users).save(user);
        verify(emailService).sendOtp(eq(user.getEmail()), eq(user.getFullName()), eq("Sign-in"), argThat(code -> code.matches("\\d{6}")));
    }

    @Test
    void loginOtpIsOneTimeAndReturnsJwt() {
        var user = user();
        user.setLoginOtpHash("bcrypt-hash");
        user.setLoginOtpExpiresAt(Instant.now().plusSeconds(120));
        when(users.findByEmail("student@example.edu")).thenReturn(Optional.of(user));
        when(passwords.matches("123456", "bcrypt-hash")).thenReturn(true);
        when(jwtService.generateToken(user.getEmail(), UserRole.STUDENT.name())).thenReturn("jwt-token");

        var result = auth.loginWithOtp(new OtpLoginRequest(user.getEmail(), "123456"));

        assertEquals("jwt-token", result.accessToken());
        assertNull(user.getLoginOtpHash());
        assertNull(user.getLoginOtpExpiresAt());
        verify(users).save(user);
    }

    @Test
    void invalidLoginOtpIncrementsAttemptCounter() {
        var user = user();
        user.setLoginOtpHash("bcrypt-hash");
        user.setLoginOtpExpiresAt(Instant.now().plusSeconds(120));
        when(users.findByEmail("student@example.edu")).thenReturn(Optional.of(user));
        when(passwords.matches("000000", "bcrypt-hash")).thenReturn(false);

        assertThrows(IllegalArgumentException.class,
                () -> auth.loginWithOtp(new OtpLoginRequest(user.getEmail(), "000000")));

        assertEquals(1, user.getLoginOtpFailedAttempts());
        verify(users).save(user);
    }

    private User user() {
        var user = new User();
        user.setId(7L);
        user.setFullName("Campus Student");
        user.setEmail("student@example.edu");
        user.setPasswordHash("password-hash");
        user.setRole(UserRole.STUDENT);
        return user;
    }
}
