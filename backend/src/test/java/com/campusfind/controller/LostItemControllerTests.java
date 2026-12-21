package com.campusfind.controller;

import com.campusfind.config.JwtService;
import com.campusfind.dto.FoundItemDtos.LostItemRequest;
import com.campusfind.entity.CustodyHolder;
import com.campusfind.entity.FoundItem;
import com.campusfind.entity.FoundItemStatus;
import com.campusfind.entity.ItemCategory;
import com.campusfind.entity.LostItem;
import com.campusfind.entity.LostItemStatus;
import com.campusfind.entity.User;
import com.campusfind.entity.UserRole;
import com.campusfind.repository.FoundItemRepository;
import com.campusfind.repository.LostItemRepository;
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
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LostItemControllerTests {
    @LocalServerPort
    private int port;

    @Autowired private UserRepository users;
    @Autowired private FoundItemRepository foundItems;
    @Autowired private LostItemRepository lostItems;
    @Autowired private JwtService jwtService;
    @Autowired private ObjectMapper objectMapper;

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

    @Test
    void publicFeedShowsOpenFoundItemsToOtherAccounts() throws Exception {
        var finder = createUser("finder");
        var found = createFoundItem(finder, Instant.now());
        var staffReceived = createFoundItem(finder, Instant.now(), FoundItemStatus.IN_STAFF_CUSTODY);
        var pendingDropOff = createFoundItem(finder, Instant.now(), FoundItemStatus.PENDING_DROP_OFF);
        var request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/found-items?size=20"))
                .GET()
                .build();

        var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        var content = objectMapper.readTree(response.body()).get("content");
        boolean visible = false;
        boolean staffReceivedVisible = false;
        boolean pendingDropOffVisible = false;
        for (var item : content) {
            if (item.get("id").asLong() == found.getId()) visible = true;
            if (item.get("id").asLong() == staffReceived.getId()) staffReceivedVisible = true;
            if (item.get("id").asLong() == pendingDropOff.getId()) pendingDropOffVisible = true;
        }
        assertTrue(visible);
        assertTrue(staffReceivedVisible);
        assertTrue(pendingDropOffVisible);
    }

    @Test
    void lostReportMatchesAnOpenFoundItemFromAnotherAccountEvenWhenOlderThanTwoWeeks() throws Exception {
        var finder = createUser("finder");
        var lostOwner = createUser("lost");
        var itemTime = Instant.now().minus(30, ChronoUnit.DAYS);
        var found = createFoundItem(finder, itemTime);
        var staffReceived = createFoundItem(finder, itemTime, FoundItemStatus.IN_STAFF_CUSTODY);
        var pendingDropOff = createFoundItem(finder, itemTime, FoundItemStatus.PENDING_DROP_OFF);
        var lostRequest = new LostItemRequest(ItemCategory.ELECTRONICS, "LAPTOP", "ACME", "BLACK",
                "Black laptop", "Library", itemTime);
        var response = reportLost(lostOwner, lostRequest);

        assertEquals(200, response.statusCode());
        var matches = objectMapper.readTree(response.body()).get("matches");
        boolean matched = false;
        boolean staffReceivedMatched = false;
        boolean pendingDropOffMatched = false;
        for (var match : matches) {
            if (match.get("itemCode").asText().equals(found.getItemCode())) matched = true;
            if (match.get("itemCode").asText().equals(staffReceived.getItemCode())) staffReceivedMatched = true;
            if (match.get("itemCode").asText().equals(pendingDropOff.getItemCode())) pendingDropOffMatched = true;
        }
        assertTrue(matched);
        assertTrue(staffReceivedMatched);
        assertTrue(pendingDropOffMatched);
    }

    @Test
    void foundReportDetailsMatchLostReportsCreatedFirst() throws Exception {
        var finder = createUser("finder");
        var lostOwner = createUser("lost");
        var lost = createLostItem(lostOwner);
        var found = createFoundItem(finder, Instant.now(), FoundItemStatus.PENDING_DROP_OFF);
        var request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/found-items/" + found.getId()))
                .GET()
                .build();

        var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        var matches = objectMapper.readTree(response.body()).get("matches");
        boolean matched = false;
        for (var match : matches) {
            if (match.get("id").asLong() == lost.getId()) matched = true;
        }
        assertTrue(matched);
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

    private FoundItem createFoundItem(User finder, Instant foundAt) {
        return createFoundItem(finder, foundAt, FoundItemStatus.OPEN);
    }

    private FoundItem createFoundItem(User finder, Instant foundAt, FoundItemStatus status) {
        var item = new FoundItem();
        item.setFinder(finder);
        item.setItemCode("CF-" + Long.toString(System.nanoTime(), 36).toUpperCase());
        item.setCategory(ItemCategory.ELECTRONICS);
        item.setSubtype("LAPTOP");
        item.setBrand("ACME");
        item.setPrimaryColor("BLACK");
        item.setPublicSummary("Black ACME laptop");
        item.setOriginalImageUrl("private-image.jpg");
        item.setCustodyHolder(status == FoundItemStatus.IN_STAFF_CUSTODY ||
                status == FoundItemStatus.PENDING_DROP_OFF
                ? CustodyHolder.SECURITY_DESK : CustodyHolder.FINDER);
        item.setStatus(status);
        item.setFoundLocation("Library");
        item.setFoundAt(foundAt);
        return foundItems.saveAndFlush(item);
    }

    private HttpResponse<String> reportLost(User owner, LostItemRequest lostRequest) throws Exception {
        var token = jwtService.generateToken(owner.getEmail(), owner.getRole().name());
        var request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/lost-items"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(lostRequest)))
                .build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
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
