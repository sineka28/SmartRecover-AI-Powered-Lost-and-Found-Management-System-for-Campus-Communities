package com.smartrecover.smartrecover.controller;

import com.smartrecover.smartrecover.dto.ApiResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.regex.Pattern;

@RestController
public class FileUploadController {

    private static final long MAX_FILE_SIZE_BYTES = 5L * 1024L * 1024L; // 5MB
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp", "gif");
    private static final Map<String, String> EXTENSION_TO_MIME = Map.of(
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "png", "image/png",
            "webp", "image/webp",
            "gif", "image/gif"
    );
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "image/jpeg", "image/jpg", "image/png", "image/webp", "image/gif"
    );
    private static final Pattern SAFE_FILENAME_PATTERN =
            Pattern.compile("^[a-fA-F0-9\\-]{36}(?:_[a-zA-Z0-9_\\-]{1,40})?\\.(jpg|jpeg|png|webp|gif)$");

    private final Path uploadRoot;

    public FileUploadController(@Value("${app.upload.dir:uploads}") String uploadDir) {
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @PostMapping("/api/upload")
    public ResponseEntity<?> uploadFile(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Please select an image file to upload"));
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                    .body(ApiResponse.error("File size exceeds the maximum allowed limit (5MB)"));
        }

        String originalName = file.getOriginalFilename();
        String ext = extractSafeExtension(originalName);
        if (ext == null || !ALLOWED_EXTENSIONS.contains(ext)) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Invalid file type. Allowed image formats: JPG, JPEG, PNG, WEBP, GIF"));
        }

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_MIME_TYPES.contains(contentType.toLowerCase(Locale.ROOT))) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Invalid MIME type. Only JPG, PNG, WEBP, and GIF images are allowed"));
        }

        try {
            // Verify magic bytes so renamed HTML/SVG/JS/executables are rejected
            if (!matchesImageMagicBytes(file, ext)) {
                return ResponseEntity.badRequest()
                        .body(ApiResponse.error("File content does not match a supported image format"));
            }

            Files.createDirectories(uploadRoot);
            String fileName = UUID.randomUUID() + "." + ext;
            Path destination = uploadRoot.resolve(fileName).normalize();
            if (!destination.startsWith(uploadRoot)) {
                return ResponseEntity.badRequest().body(ApiResponse.error("Invalid destination path"));
            }

            try (InputStream in = file.getInputStream()) {
                Files.copy(in, destination, StandardCopyOption.REPLACE_EXISTING);
            }

            String fileUrl = "/api/files/" + fileName;
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(Map.of("url", fileUrl, "fileName", fileName));
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error("Could not store uploaded image. Check storage configuration."));
        }
    }

    /** Authenticated image download endpoint (preferred). */
    @GetMapping("/api/files/{fileName:.+}")
    public ResponseEntity<Resource> serveApiFile(@PathVariable String fileName) {
        return serveSafeImage(fileName);
    }

    /** Authenticated legacy route for previously saved /uploads/... records. */
    @GetMapping("/uploads/{fileName:.+}")
    public ResponseEntity<Resource> serveLegacyFile(@PathVariable String fileName) {
        return serveSafeImage(fileName);
    }

    private ResponseEntity<Resource> serveSafeImage(String fileName) {
        if (fileName == null || !SAFE_FILENAME_PATTERN.matcher(fileName).matches()) {
            return ResponseEntity.badRequest().build();
        }
        try {
            Path resolved = uploadRoot.resolve(fileName).normalize();
            if (!resolved.startsWith(uploadRoot) || !Files.isRegularFile(resolved)) {
                return ResponseEntity.notFound().build();
            }
            String ext = extractSafeExtension(fileName);
            String mime = EXTENSION_TO_MIME.getOrDefault(ext, MediaType.APPLICATION_OCTET_STREAM_VALUE);
            Resource resource = new UrlResource(resolved.toUri());

            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(mime))
                    .header("X-Content-Type-Options", "nosniff")
                    .header("Content-Security-Policy", "default-src 'none'; sandbox")
                    .header(HttpHeaders.CACHE_CONTROL, "private, max-age=3600")
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + fileName + "\"")
                    .body(resource);
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }

    static String extractSafeExtension(String originalName) {
        if (originalName == null || originalName.isBlank()) return null;
        // Strip any directory segments before inspecting extension
        String baseName = originalName.replace('\\', '/');
        int lastSlash = baseName.lastIndexOf('/');
        if (lastSlash >= 0) {
            baseName = baseName.substring(lastSlash + 1);
        }
        int lastDot = baseName.lastIndexOf('.');
        if (lastDot <= 0 || lastDot == baseName.length() - 1) return null;
        return baseName.substring(lastDot + 1).toLowerCase(Locale.ROOT).trim();
    }

    static boolean matchesImageMagicBytes(MultipartFile file, String ext) throws IOException {
        byte[] header = new byte[12];
        int read;
        try (InputStream in = file.getInputStream()) {
            read = in.read(header);
        }
        if (read < 6) return false;

        return switch (ext) {
            case "jpg", "jpeg" -> read >= 3
                    && (header[0] & 0xFF) == 0xFF
                    && (header[1] & 0xFF) == 0xD8
                    && (header[2] & 0xFF) == 0xFF;
            case "png" -> read >= 8
                    && (header[0] & 0xFF) == 0x89
                    && header[1] == 0x50
                    && header[2] == 0x4E
                    && header[3] == 0x47
                    && header[4] == 0x0D
                    && header[5] == 0x0A
                    && header[6] == 0x1A
                    && header[7] == 0x0A;
            case "gif" -> read >= 6
                    && header[0] == 'G' && header[1] == 'I' && header[2] == 'F'
                    && header[3] == '8' && (header[4] == '7' || header[4] == '9')
                    && header[5] == 'a';
            case "webp" -> read >= 12
                    && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                    && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P';
            default -> false;
        };
    }
}
