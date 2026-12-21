package com.campusfind.controller;

import com.campusfind.dto.UserProfileDtos.ProfileResponse;
import com.campusfind.entity.User;
import com.campusfind.service.UserProfileService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserProfileController {
    private final UserProfileService profiles;

    public UserProfileController(UserProfileService profiles) {
        this.profiles = profiles;
    }

    @GetMapping("/me")
    public ProfileResponse profile(@AuthenticationPrincipal User user) {
        return profiles.getProfile(user);
    }
}
