package com.campusfind.dto;

import com.campusfind.entity.*;
import java.time.Instant;
import java.util.List;

public class FoundItemDtos {
    public record PublicFoundItem(Long id, String itemCode, ItemCategory category, String subtype,
                                  String brand, String primaryColor, String publicSummary,
                                  String blurredImageUrl, CustodyHolder custodyHolder,
                                  FoundItemStatus status, String foundLocation, Instant foundAt) {}
    public record FoundItemDetail(Long id, String itemCode, ItemCategory category, String subtype,
                                  String brand, String primaryColor, String publicSummary,
                                  String blurredImageUrl, CustodyHolder custodyHolder,
                                  FoundItemStatus status, String foundLocation, Instant foundAt,
                                  List<LostMatchResponse> matches) {}
    public record LostMatchResponse(Long id, int score, String summary, ItemCategory category,
                                    String lostLocation, Instant lostAt) {}
    public record LostItemRequest(ItemCategory category, String subtype, String brand, String primaryColor,
                                  String description, String lostLocation, Instant lostAt) {}
    public record MatchResponse(Long id, String itemCode, int score, String publicSummary,
                                String blurredImageUrl, String foundLocation, Instant foundAt) {}
}
