package com.campusfind.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.*;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class ImagePrivacyService {
    private static final String ORIGINAL_PREFIX = "cloudinary:authenticated:";
    private static final String PREVIEW_PREFIX = "cloudinary:upload:";
    private final Path storageDir;
    private final Cloudinary cloudinary;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Autowired
    public ImagePrivacyService(
            @Value("${campusfind.storage-dir:./storage}") String storageDir,
            @Value("${campusfind.storage-provider:filesystem}") String storageProvider,
            @Value("${campusfind.cloudinary-url:}") String cloudinaryUrl) throws IOException {
        this(storageDir, storageProvider, createCloudinary(storageProvider, cloudinaryUrl));
    }

    ImagePrivacyService(String storageDir) throws IOException {
        this(storageDir, "filesystem", (Cloudinary) null);
    }

    ImagePrivacyService(String storageDir, String storageProvider, Cloudinary cloudinary) throws IOException {
        this.storageDir = Paths.get(storageDir).toAbsolutePath().normalize();
        if ("filesystem".equalsIgnoreCase(storageProvider)) {
            Files.createDirectories(this.storageDir.resolve("original"));
            Files.createDirectories(this.storageDir.resolve("blurred"));
            this.cloudinary = null;
        } else if ("cloudinary".equalsIgnoreCase(storageProvider)) {
            if (cloudinary == null) throw new IllegalStateException("Cloudinary storage is not configured");
            this.cloudinary = cloudinary;
        } else {
            throw new IllegalArgumentException("Unsupported image storage provider: " + storageProvider);
        }
    }

    public String saveOriginal(MultipartFile file, String itemCode) {
        try {
            byte[] imageBytes = file.getBytes();
            if (ImageIO.read(new ByteArrayInputStream(imageBytes)) == null) {
                throw new IllegalArgumentException("Uploaded file is not a supported image");
            }
            String extension = fileExtension(file.getOriginalFilename());
            if (cloudinary != null) {
                return uploadCloudinary(imageBytes, itemCode, "original", "authenticated", ORIGINAL_PREFIX);
            }
            String name = itemCode + "-original-" + UUID.randomUUID() + extension;
            Path target = storageDir.resolve("original").resolve(name);
            Files.write(target, imageBytes, StandardOpenOption.CREATE_NEW);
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
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(readImage(originalPath)));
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

            ByteArrayOutputStream output = new ByteArrayOutputStream();
            if (!ImageIO.write(preview, "jpg", output)) throw new IOException("JPEG encoder is unavailable");
            byte[] previewBytes = output.toByteArray();
            if (cloudinary != null) {
                return uploadCloudinary(previewBytes, itemCode, "preview", "upload", PREVIEW_PREFIX);
            }
            Path target = storageDir.resolve("blurred").resolve(itemCode + "-preview.jpg");
            Files.write(target, previewBytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            return target.toString();
        } catch (Exception e) { throw new IllegalStateException("Unable to create blurred image preview", e); }
    }

    public Resource originalResource(String reference) {
        if (reference.startsWith(ORIGINAL_PREFIX)) {
            byte[] content = readImage(reference);
            String format = cloudinaryReference(reference, ORIGINAL_PREFIX).format();
            return resource(content, "original." + format);
        }
        return new FileSystemResource(reference);
    }

    public Resource previewResource(String reference) {
        if (reference.startsWith(PREVIEW_PREFIX)) {
            byte[] content = readImage(reference);
            return resource(content, "preview.jpg");
        }
        return new FileSystemResource(reference);
    }

    public String publicPreviewUrl(String reference) {
        if (cloudinary == null || !reference.startsWith(PREVIEW_PREFIX)) return null;
        CloudinaryReference parsed = cloudinaryReference(reference, PREVIEW_PREFIX);
        return cloudinary.url()
                .secure(true)
                .resourceType("image")
                .type("upload")
                .format(parsed.format())
                .generate(parsed.publicId());
    }

    public MediaType mediaType(String reference) {
        String format;
        if (reference.startsWith(ORIGINAL_PREFIX)) {
            format = cloudinaryReference(reference, ORIGINAL_PREFIX).format();
        } else if (reference.startsWith(PREVIEW_PREFIX)) {
            format = cloudinaryReference(reference, PREVIEW_PREFIX).format();
        } else {
            format = extensionFromPath(reference);
        }
        return switch (format.toLowerCase()) {
            case "jpg", "jpeg" -> MediaType.IMAGE_JPEG;
            case "png" -> MediaType.IMAGE_PNG;
            case "gif" -> MediaType.IMAGE_GIF;
            case "bmp" -> MediaType.parseMediaType("image/bmp");
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }

    private byte[] readImage(String reference) {
        if (reference.startsWith(ORIGINAL_PREFIX)) {
            CloudinaryReference parsed = cloudinaryReference(reference, ORIGINAL_PREFIX);
            try {
                String signedUrl = cloudinary.privateDownload(parsed.publicId(), parsed.format(),
                        ObjectUtils.asMap(
                                "type", "authenticated",
                                "resource_type", "image",
                                "expires_at", Instant.now().plusSeconds(120).getEpochSecond()));
                return download(signedUrl);
            } catch (Exception e) {
                throw new IllegalStateException("Unable to retrieve private image from Cloudinary", e);
            }
        }
        if (reference.startsWith(PREVIEW_PREFIX)) {
            return download(publicPreviewUrl(reference));
        }
        try {
            return Files.readAllBytes(Paths.get(reference));
        } catch (IOException e) {
            throw new IllegalStateException("Unable to read stored image", e);
        }
    }

    private byte[] download(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(20))
                    .GET()
                    .build();
            HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("Image storage returned HTTP " + response.statusCode());
            }
            return response.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Image retrieval was interrupted", e);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to retrieve stored image", e);
        }
    }

    private String uploadCloudinary(byte[] content, String itemCode, String kind, String type, String prefix) {
        String publicId = "campusfind/" + kind + "/" + itemCode + "-" + UUID.randomUUID();
        try {
            Map<?, ?> result = cloudinary.uploader().upload(content, ObjectUtils.asMap(
                    "public_id", publicId,
                    "resource_type", "image",
                    "type", type,
                    "overwrite", false,
                    "unique_filename", false));
            Object storedId = result.get("public_id");
            Object storedFormat = result.get("format");
            if (storedId == null || storedFormat == null) {
                throw new IllegalStateException("Cloudinary returned incomplete image metadata");
            }
            return prefix + storedId + "|" + storedFormat;
        } catch (Exception e) {
            throw new IllegalStateException("Unable to upload image to Cloudinary", e);
        }
    }

    private CloudinaryReference cloudinaryReference(String reference, String prefix) {
        String value = reference.substring(prefix.length());
        int separator = value.lastIndexOf('|');
        if (separator <= 0 || separator == value.length() - 1) {
            throw new IllegalArgumentException("Stored Cloudinary image reference is invalid");
        }
        return new CloudinaryReference(value.substring(0, separator), value.substring(separator + 1));
    }

    private Resource resource(byte[] content, String filename) {
        return new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return filename;
            }
        };
    }

    private String extensionFromPath(String reference) {
        String name = Paths.get(reference).getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot >= 0 ? name.substring(dot + 1) : "";
    }

    private static Cloudinary createCloudinary(String provider, String cloudinaryUrl) {
        if (!"cloudinary".equalsIgnoreCase(provider)) return null;
        if (cloudinaryUrl == null || cloudinaryUrl.isBlank()) {
            throw new IllegalStateException("CLOUDINARY_URL is required when Cloudinary storage is enabled");
        }
        return new Cloudinary(cloudinaryUrl);
    }

    private record CloudinaryReference(String publicId, String format) {}

    private String fileExtension(String name) {
        if (name == null) return ".jpg";
        int dot = name.lastIndexOf('.');
        if (dot < 0) return ".jpg";
        String extension = name.substring(dot).toLowerCase();
        return extension.matches("\\.[a-z0-9]{1,5}") ? extension : ".jpg";
    }
}
