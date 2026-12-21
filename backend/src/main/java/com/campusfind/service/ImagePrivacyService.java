package com.campusfind.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.*;

@Service
public class ImagePrivacyService {
    private final Path storageDir;

    public ImagePrivacyService(@Value("${campusfind.storage-dir:./storage}") String storageDir) throws IOException {
        this.storageDir = Paths.get(storageDir).toAbsolutePath().normalize();
        Files.createDirectories(this.storageDir.resolve("original"));
        Files.createDirectories(this.storageDir.resolve("blurred"));
    }

    public String saveOriginal(MultipartFile file, String itemCode) {
        try {
            if (ImageIO.read(new ByteArrayInputStream(file.getBytes())) == null) {
                throw new IllegalArgumentException("Uploaded file is not a supported image");
            }
            String extension = fileExtension(file.getOriginalFilename());
            String name = itemCode + "-original-" + System.currentTimeMillis() + extension;
            Path target = storageDir.resolve("original").resolve(name);
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return target.toString();
        } catch (IllegalArgumentException e) { throw e; }
        catch (Exception e) { throw new IllegalStateException("Unable to store uploaded image", e); }
    }

    public String createBlurredPreview(String originalPath, String itemCode) {
        return createPreview(originalPath, itemCode, 24);
    }

    public String createDocumentPreview(String originalPath, String itemCode) {
        return createPreview(originalPath, itemCode, 64);
    }

    private String createPreview(String originalPath, String itemCode, int pixelationFactor) {
        try {
            BufferedImage image = ImageIO.read(Paths.get(originalPath).toFile());
            if (image == null) return null;
            int width = Math.min(image.getWidth(), 900);
            int height = Math.max(1, (int) (image.getHeight() * ((double) width / image.getWidth())));
            BufferedImage thumbnail = new BufferedImage(Math.max(1, width / pixelationFactor),
                    Math.max(1, height / pixelationFactor), BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = thumbnail.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(image, 0, 0, thumbnail.getWidth(), thumbnail.getHeight(), null);
            graphics.dispose();
            BufferedImage preview = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            graphics = preview.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(thumbnail, 0, 0, width, height, null);
            graphics.dispose();
            Path target = storageDir.resolve("blurred").resolve(itemCode + "-preview.jpg");
            ImageIO.write(preview, "jpg", target.toFile());
            return target.toString();
        } catch (Exception e) { throw new IllegalStateException("Unable to create blurred image preview", e); }
    }

    private String fileExtension(String name) {
        if (name == null) return ".jpg";
        int dot = name.lastIndexOf('.');
        if (dot < 0) return ".jpg";
        String extension = name.substring(dot).toLowerCase();
        return extension.matches("\\.[a-z0-9]{1,5}") ? extension : ".jpg";
    }
}
