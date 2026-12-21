package com.campusfind.controller;

import com.campusfind.config.JwtService;
import com.campusfind.entity.User;
import com.campusfind.entity.UserRole;
import com.campusfind.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UserProfileControllerTests {
    @LocalServerPort
    private int port;

    @Autowired private UserRepository users;
    @Autowired private JwtService jwtService;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void unauthenticatedProfileRequestReturnsUnauthorized() throws Exception {
        var request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/users/me"))
                .GET()
                .build();
        var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(401, response.statusCode());
    }

    @Test
    void authenticatedProfileRequestReturnsOwnProfile() throws Exception {
        var user = new User();
        user.setFullName("Profile Test");
        user.setEmail("profile-" + System.nanoTime() + "@example.edu");
        user.setPasswordHash("test-hash");
        user.setRole(UserRole.STUDENT);
        users.saveAndFlush(user);

        var token = jwtService.generateToken(user.getEmail(), user.getRole().name());
        var request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/users/me"))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        var profile = objectMapper.readTree(response.body());
        assertEquals(user.getEmail(), profile.get("email").asText());
        assertTrue(profile.get("history").isArray());
    }
}
