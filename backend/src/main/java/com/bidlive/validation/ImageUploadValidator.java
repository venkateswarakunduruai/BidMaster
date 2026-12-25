package com.bidlive.validation;

import java.io.IOException;
import java.util.Locale;
import java.util.Set;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.bidlive.exception.BadRequestException;

@Component
public class ImageUploadValidator {

    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_MIME = Set.of("image/jpeg", "image/png", "image/webp");
    private static final Set<String> ALLOWED_EXT = Set.of(".jpg", ".jpeg", ".png", ".webp");

    public String validateAndGetExtension(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please select a valid image file to upload.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BadRequestException("Image size must not exceed 5 MB.");
        }

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_MIME.contains(contentType.toLowerCase(Locale.ROOT))) {
            throw new BadRequestException("Only JPEG, PNG, and WebP images are permitted.");
        }

        String originalName = file.getOriginalFilename();
        String ext = extractExtension(originalName);
        if (!ALLOWED_EXT.contains(ext)) {
            throw new BadRequestException("Invalid image file extension. Use .jpg, .jpeg, .png, or .webp.");
        }

        try {
            byte[] header = file.getBytes();
            if (!hasValidImageSignature(header)) {
                throw new BadRequestException("Uploaded file content does not match a valid JPEG, PNG, or WebP image.");
            }
        } catch (IOException ex) {
            throw new BadRequestException("Unable to read uploaded image file.");
        }

        return ext;
    }

    private String extractExtension(String filename) {
        if (filename == null) return "";
        int idx = filename.lastIndexOf('.');
        return idx >= 0 ? filename.substring(idx).toLowerCase(Locale.ROOT) : "";
    }

    private boolean hasValidImageSignature(byte[] b) {
        if (b == null || b.length < 12) return false;
        // JPEG: FF D8 FF
        boolean jpeg = (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF;
        // PNG: 89 50 4E 47
        boolean png = (b[0] & 0xFF) == 0x89 && b[1] == 0x50 && b[2] == 0x4E && b[3] == 0x47;
        // WEBP: RIFF....WEBP
        boolean webp = b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P';
        return jpeg || png || webp;
    }
}
