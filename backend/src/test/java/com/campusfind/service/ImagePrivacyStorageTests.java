package com.campusfind.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.Uploader;
import com.cloudinary.Url;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.http.MediaType;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ImagePrivacyStorageTests {
    @TempDir
    Path tempDir;

    @Test
    void cloudinaryOriginalUploadsAsAuthenticatedAsset() throws Exception {
        Cloudinary cloudinary = mock(Cloudinary.class);
        Uploader uploader = mock(Uploader.class);
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(any(), anyMap())).thenReturn(Map.of(
                "public_id", "campusfind/original/CF-1234-asset",
                "format", "png"));

        var image = new MockMultipartFile("image", "card.png", MediaType.IMAGE_PNG_VALUE, pngImage());
        var storage = new ImagePrivacyService(tempDir.toString(), "cloudinary", cloudinary);

        String reference = storage.saveOriginal(image, "CF-1234");

        assertTrue(reference.startsWith("cloudinary:authenticated:"));
        assertTrue(reference.endsWith("|png"));
        var options = org.mockito.ArgumentCaptor.forClass(Map.class);
        verify(uploader).upload(any(), options.capture());
        assertEquals("authenticated", options.getValue().get("type"));
        assertEquals("image", options.getValue().get("resource_type"));
    }

    @Test
    void cloudinaryPreviewsUseHttpsPublicDeliveryUrl() throws Exception {
        Cloudinary cloudinary = mock(Cloudinary.class);
        Url url = mock(Url.class);
        when(cloudinary.url()).thenReturn(url);
        when(url.secure(true)).thenReturn(url);
        when(url.resourceType("image")).thenReturn(url);
        when(url.type("upload")).thenReturn(url);
        when(url.format("jpg")).thenReturn(url);
        when(url.generate("campusfind/preview/CF-1234-asset"))
                .thenReturn("https://res.cloudinary.com/example/image/upload/campusfind/preview/CF-1234-asset.jpg");
        var storage = new ImagePrivacyService(tempDir.toString(), "cloudinary", cloudinary);

        String deliveryUrl = storage.publicPreviewUrl("cloudinary:upload:campusfind/preview/CF-1234-asset|jpg");

        assertEquals("https://res.cloudinary.com/example/image/upload/campusfind/preview/CF-1234-asset.jpg", deliveryUrl);
    }

    @Test
    void cloudinaryStorageRequiresCredentials() {
        assertThrows(IllegalStateException.class,
                () -> new ImagePrivacyService(tempDir.toString(), "cloudinary", (Cloudinary) null));
    }

    private byte[] pngImage() throws Exception {
        var image = new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB);
        var output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}
