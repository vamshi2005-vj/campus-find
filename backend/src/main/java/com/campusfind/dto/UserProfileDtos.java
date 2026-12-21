package com.campusfind.dto;

import com.campusfind.entity.UserRole;

import java.time.Instant;
import java.util.List;

public class UserProfileDtos {
    public record ProfileResponse(Long id, String fullName, String email, String rollNumber,
                                  UserRole role, Instant memberSince, List<Activity> history) {}

    public record Activity(Long id, String type, String itemCode, String itemLabel, String category,
                           String status, String location, Instant occurredAt) {}
}
