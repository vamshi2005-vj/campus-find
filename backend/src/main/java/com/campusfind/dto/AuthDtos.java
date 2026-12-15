package com.campusfind.dto;

import com.campusfind.entity.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class AuthDtos {
    public record RegisterRequest(@NotBlank @Size(max=120) String fullName,
                                  @Email @NotBlank @Size(max=150) String email,
                                  @NotBlank @Size(min=8,max=128) String password,
                                  @NotBlank @Size(min=8,max=128) String confirmPassword,
                                  String rollNumber) {}
    public record LoginRequest(@Email @NotBlank String email,
                               @NotBlank String password) {}
    public record EmailRequest(@Email @NotBlank String email) {}
    public record OtpVerificationRequest(@Email @NotBlank String email,
                                         @NotBlank @Pattern(regexp = "\\d{6}") String otp) {}
    public record OtpLoginRequest(@Email @NotBlank String email,
                                  @NotBlank @Pattern(regexp = "\\d{6}") String otp) {}
    public record PasswordResetRequest(@Email @NotBlank String email,
                                       @NotBlank @Pattern(regexp = "\\d{6}") String otp,
                                       @NotBlank @Size(min = 8, max = 128) String newPassword) {}
    public record UserProfile(Long id, String fullName, String email, String rollNumber, UserRole role) {}
    public record AuthResponse(String accessToken, UserProfile user) {}
    public record MessageResponse(String message) {}
}
