package com.campusfind.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "pending_registrations")
public class PendingRegistration {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 150)
    private String email;
    @Column(nullable = false, length = 120)
    private String fullName;
    @Column(nullable = false, length = 255)
    private String passwordHash;
    @Column(length = 40)
    private String rollNumber;
    @Column(length = 255)
    private String registrationOtpHash;
    private Instant registrationOtpExpiresAt;
    private Instant registrationOtpLastSentAt;
    @Column(nullable = false)
    private int registrationOtpFailedAttempts;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    @JsonIgnore
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getRollNumber() { return rollNumber; }
    public void setRollNumber(String rollNumber) { this.rollNumber = rollNumber; }
    @JsonIgnore
    public String getRegistrationOtpHash() { return registrationOtpHash; }
    public void setRegistrationOtpHash(String registrationOtpHash) { this.registrationOtpHash = registrationOtpHash; }
    @JsonIgnore
    public Instant getRegistrationOtpExpiresAt() { return registrationOtpExpiresAt; }
    public void setRegistrationOtpExpiresAt(Instant registrationOtpExpiresAt) { this.registrationOtpExpiresAt = registrationOtpExpiresAt; }
    @JsonIgnore
    public Instant getRegistrationOtpLastSentAt() { return registrationOtpLastSentAt; }
    public void setRegistrationOtpLastSentAt(Instant registrationOtpLastSentAt) { this.registrationOtpLastSentAt = registrationOtpLastSentAt; }
    public int getRegistrationOtpFailedAttempts() { return registrationOtpFailedAttempts; }
    public void setRegistrationOtpFailedAttempts(int attempts) { this.registrationOtpFailedAttempts = attempts; }
}
