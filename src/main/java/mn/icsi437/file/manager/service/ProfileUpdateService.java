package mn.icsi437.file.manager.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class ProfileUpdateService {

    @Value("${services.profile}")
    private String profileServiceUrl;

    private final RestClient restClient = RestClient.create();

    public void updateAvatar(Long userId, String username, String roles, String avatarUrl) {
        // Fetch the current profile so we can do a full PUT without nulling other fields
        ProfilePayload current = restClient.get()
                .uri(profileServiceUrl + "/users/" + userId)
                .header("X-User-Id", String.valueOf(userId))
                .header("X-Username", username != null ? username : "")
                .header("X-User-Roles", roles != null ? roles : "")
                .retrieve()
                .body(ProfilePayload.class);

        if (current == null) {
            throw new IllegalStateException("Profile " + userId + " not found");
        }

        current.avatarUrl = avatarUrl;

        restClient.put()
                .uri(profileServiceUrl + "/users/" + userId)
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-User-Id", String.valueOf(userId))
                .header("X-Username", username != null ? username : "")
                .header("X-User-Roles", roles != null ? roles : "")
                .body(current)
                .retrieve()
                .toBodilessEntity();
    }

    /**
     * Mirror of ProfileDTO. Kept here so the file-manager doesn't import the profile service.
     * The @JsonProperty annotations match the wire format used by the profile service.
     */
    static class ProfilePayload {
        public Long id;
        public String name;
        public String email;
        public String bio;
        public String phone;
        @JsonProperty("avatar_url")
        public String avatarUrl;
    }
}