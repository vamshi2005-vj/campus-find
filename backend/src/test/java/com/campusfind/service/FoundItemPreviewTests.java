package com.campusfind.service;

import com.campusfind.entity.FoundItem;
import com.campusfind.entity.FoundItemStatus;
import com.campusfind.entity.ItemCategory;
import com.campusfind.entity.CustodyHolder;
import com.campusfind.repository.ClaimRepository;
import com.campusfind.repository.CustodyLogRepository;
import com.campusfind.repository.FoundItemRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.ApplicationEventPublisher;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class FoundItemPreviewTests {
    @TempDir
    Path tempDir;

    @Test
    void createsAndPersistsStronglyBlurredPreviewForExistingDocumentReport() throws Exception {
        var original = tempDir.resolve("original.jpg");
        var image = new BufferedImage(600, 400, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
        graphics.setColor(Color.BLACK);
        graphics.drawString("SAMPLE DOCUMENT", 100, 200);
        graphics.dispose();
        ImageIO.write(image, "jpg", original.toFile());

        var foundItems = mock(FoundItemRepository.class);
        var service = new FoundItemService(foundItems, mock(CustodyLogRepository.class),
                mock(ClaimRepository.class), new ImagePrivacyService(tempDir.resolve("storage").toString()),
                mock(ApplicationEventPublisher.class));
        var item = new FoundItem();
        item.setId(42L);
        item.setItemCode("CF-4242");
        item.setCategory(ItemCategory.CERTIFICATE);
        item.setStatus(FoundItemStatus.OPEN);
        item.setCustodyHolder(CustodyHolder.FINDER);
        item.setOriginalImageUrl(original.toString());

        var publicItem = service.toPublic(item);

        assertNotNull(publicItem.blurredImageUrl());
        assertTrue(Files.exists(Path.of(item.getBlurredImageUrl())));
        verify(foundItems).save(item);
    }
}
