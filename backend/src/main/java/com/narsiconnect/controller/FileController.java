package com.narsiconnect.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/files")
public class FileController {
    private final Path uploadDir;

    public FileController(@Value("${app.upload.dir:./uploads}") String uploadDir) throws IOException {
        this.uploadDir = Path.of(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(this.uploadDir);
    }

    @PostMapping("/upload")
    public ResponseEntity<?> upload(@RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) return ResponseEntity.badRequest().body(Map.of("message", "Empty file"));
        String original = StringUtils.cleanPath(file.getOriginalFilename() == null ? "file" : file.getOriginalFilename());
        String ext = "";
        int dot = original.lastIndexOf('.');
        if (dot >= 0) ext = original.substring(dot);
        String stored = UUID.randomUUID() + ext;
        Files.copy(file.getInputStream(), uploadDir.resolve(stored), StandardCopyOption.REPLACE_EXISTING);

        long bytes = file.getSize();
        String size = bytes > 1048576 ? String.format("%.1f MB", bytes / 1048576.0) : Math.max(1, Math.round(bytes / 1024.0)) + " KB";
        String url = "/uploads/" + stored;
        String contentType = file.getContentType() == null ? "" : file.getContentType();
        String type = contentType.startsWith("image/") ? "image" : "file";
        return ResponseEntity.ok(Map.of(
                "url", url,
                "name", original,
                "size", size,
                "type", type
        ));
    }
}
