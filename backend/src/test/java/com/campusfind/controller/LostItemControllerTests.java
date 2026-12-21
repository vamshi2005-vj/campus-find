package com.campusfind.controller;

import com.campusfind.config.JwtService;
import com.campusfind.entity.ItemCategory;
import com.campusfind.entity.LostItem;
import com.campusfind.entity.LostItemStatus;
import com.campusfind.entity.User;
import com.campusfind.entity.UserRole;
import com.campusfind.repository.LostItemRepository;
import com.campusfind.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LostItemControllerTests {
    @LocalServerPort
    private int port;

    @Autowired private UserRepository users;
    @Autowired private LostItemRepository lostItems;
    @Autowired private JwtService jwtService;

    @Test
    void ownerCanMarkOpenLostReportAsFound() throws Exception {
        var owner = createUser("owner");
        var item = createLostItem(owner);

        var response = markFound(owner, item.getId());

        assertEquals(204, response.statusCode());
        assertEquals(LostItemStatus.FOUND, lostItems.findById(item.getId()).orElseThrow().getStatus());
    }

    @Test
    void anotherUserCannotMarkLostReportAsFound() throws Exception {
        var owner = createUser("owner");
        var otherUser = createUser("other");
        var item = createLostItem(owner);

        var response = markFound(otherUser, item.getId());

        assertEquals(404, response.statusCode());
        assertEquals(LostItemStatus.OPEN, lostItems.findById(item.getId()).orElseThrow().getStatus());
    }

    private User createUser(String prefix) {
        var user = new User();
        user.setFullName("Lost Item Test");
        user.setEmail(prefix + "-" + System.nanoTime() + "@example.edu");
        user.setPasswordHash("test-hash");
        user.setRole(UserRole.STUDENT);
        return users.saveAndFlush(user);
    }

    private LostItem createLostItem(User owner) {
        var item = new LostItem();
        item.setOwner(owner);
        item.setCategory(ItemCategory.ELECTRONICS);
        item.setSubtype("LAPTOP");
        item.setBrand("UNKNOWN");
        item.setPrimaryColor("UNKNOWN");
        item.setDescription("Test lost laptop");
        item.setLostLocation("Library");
        item.setLostAt(Instant.now());
        item.setStatus(LostItemStatus.OPEN);
        return lostItems.saveAndFlush(item);
    }

    private HttpResponse<String> markFound(User user, Long itemId) throws Exception {
        var token = jwtService.generateToken(user.getEmail(), user.getRole().name());
        var request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/lost-items/" + itemId + "/found"))
                .header("Authorization", "Bearer " + token)
                .method("PATCH", HttpRequest.BodyPublishers.noBody())
                .build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    }
}
