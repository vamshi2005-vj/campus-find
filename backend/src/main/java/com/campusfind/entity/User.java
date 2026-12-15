package com.campusfind.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "users", indexes = @Index(name = "idx_users_role", columnList = "role"))
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 120) private String fullName;
    @Column(nullable = false, unique = true, length = 150) private String email;
    @Column(nullable = false, length = 255) private String passwordHash;
    @Column(unique = true, length = 40) private String rollNumber;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private UserRole role = UserRole.STUDENT;
    @Column(nullable = false) private boolean active = true;
    @Column(length = 255) private String loginOtpHash;
    private Instant loginOtpExpiresAt;
    private Instant loginOtpLastSentAt;
    @Column(nullable = false) private int loginOtpFailedAttempts;
    @Column(length = 255) private String passwordResetOtpHash;
    private Instant passwordResetOtpExpiresAt;
    private Instant passwordResetOtpLastSentAt;
    @Column(nullable = false) private int passwordResetOtpFailedAttempts;
    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    @JsonIgnore
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getRollNumber() { return rollNumber; }
    public void setRollNumber(String rollNumber) { this.rollNumber = rollNumber; }
    public UserRole getRole() { return role; }
    public void setRole(UserRole role) { this.role = role; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    @JsonIgnore public String getLoginOtpHash() { return loginOtpHash; }
    public void setLoginOtpHash(String loginOtpHash) { this.loginOtpHash = loginOtpHash; }
    @JsonIgnore public Instant getLoginOtpExpiresAt() { return loginOtpExpiresAt; }
    public void setLoginOtpExpiresAt(Instant loginOtpExpiresAt) { this.loginOtpExpiresAt = loginOtpExpiresAt; }
    @JsonIgnore public Instant getLoginOtpLastSentAt() { return loginOtpLastSentAt; }
    public void setLoginOtpLastSentAt(Instant loginOtpLastSentAt) { this.loginOtpLastSentAt = loginOtpLastSentAt; }
    public int getLoginOtpFailedAttempts() { return loginOtpFailedAttempts; }
    public void setLoginOtpFailedAttempts(int attempts) { this.loginOtpFailedAttempts = attempts; }
    @JsonIgnore public String getPasswordResetOtpHash() { return passwordResetOtpHash; }
    public void setPasswordResetOtpHash(String passwordResetOtpHash) { this.passwordResetOtpHash = passwordResetOtpHash; }
    @JsonIgnore public Instant getPasswordResetOtpExpiresAt() { return passwordResetOtpExpiresAt; }
    public void setPasswordResetOtpExpiresAt(Instant passwordResetOtpExpiresAt) { this.passwordResetOtpExpiresAt = passwordResetOtpExpiresAt; }
    @JsonIgnore public Instant getPasswordResetOtpLastSentAt() { return passwordResetOtpLastSentAt; }
    public void setPasswordResetOtpLastSentAt(Instant passwordResetOtpLastSentAt) { this.passwordResetOtpLastSentAt = passwordResetOtpLastSentAt; }
    public int getPasswordResetOtpFailedAttempts() { return passwordResetOtpFailedAttempts; }
    public void setPasswordResetOtpFailedAttempts(int attempts) { this.passwordResetOtpFailedAttempts = attempts; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    @PreUpdate void touch() { updatedAt = Instant.now(); }
}
