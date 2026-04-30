package mn.icsi437.file.manager.controller;

import mn.icsi437.file.manager.service.ProfileUpdateService;
import mn.icsi437.file.manager.service.SpacesClient;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/files")
public class FileUploadController {

    private static final Set<String> ALLOWED_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp", "image/gif"
    );
    private static final long MAX_SIZE = 5 * 1024 * 1024; // 5MB

    private final SpacesClient spacesClient;
    private final ProfileUpdateService profileUpdateService;

    public FileUploadController(SpacesClient spacesClient, ProfileUpdateService profileUpdateService) {
        this.spacesClient = spacesClient;
        this.profileUpdateService = profileUpdateService;
    }

    @PostMapping("/avatar")
    public ResponseEntity<Map<String, Object>> uploadAvatar(
            @RequestHeader(value = "X-User-Id", required = false)    String userIdHeader,
            @RequestHeader(value = "X-Username", required = false)   String username,
            @RequestHeader(value = "X-User-Roles", required = false) String roles,
            @RequestParam("file") MultipartFile file) {

        // Auth check — gateway should have injected X-User-Id; if it didn't, refuse
        if (userIdHeader == null || userIdHeader.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Missing user identity"));
        }

        long userId;
        try {
            userId = Long.parseLong(userIdHeader);
        } catch (NumberFormatException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", "Invalid user id"));
        }

        // Validate file
        if (file.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "File is empty"));
        }
        if (file.getSize() > MAX_SIZE) {
            return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                    .body(Map.of("message", "File exceeds 5MB limit"));
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_TYPES.contains(contentType)) {
            return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                    .body(Map.of("message", "Only JPEG, PNG, WebP, GIF allowed"));
        }

        // Build a unique key: avatars/{userId}/{uuid}.{ext}
        String ext = switch (contentType) {
            case "image/jpeg" -> "jpg";
            case "image/png"  -> "png";
            case "image/webp" -> "webp";
            case "image/gif"  -> "gif";
            default -> "bin";
        };
        String key = String.format("avatars/%d/%s.%s", userId, UUID.randomUUID(), ext);

        // Upload to Spaces
        String publicUrl;
        try {
            publicUrl = spacesClient.upload(key, file.getInputStream(), file.getSize(), contentType);
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("message", "Upload failed: " + e.getMessage()));
        }

        // Update profile with the new avatar URL
        try {
            profileUpdateService.updateAvatar(userId, username, roles, publicUrl);
        } catch (Exception e) {
            // Avatar uploaded but profile update failed — log and inform the client.
            // The orphan in Spaces can be cleaned up later; not critical for a lab.
            System.err.println("Profile update failed: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of(
                            "message", "Avatar uploaded but profile not updated",
                            "url", publicUrl));
        }

        return ResponseEntity.ok(Map.of(
                "message", "Avatar uploaded",
                "url", publicUrl));
    }
}