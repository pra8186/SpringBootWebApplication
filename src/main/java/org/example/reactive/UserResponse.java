package org.example.reactive;

import org.example.model.User;

import java.time.LocalDateTime;

/**
 * JSON response DTO for user data. Excludes the password hash
 * so it is never leaked through the API.
 */
public class UserResponse {

    private final String id;
    private final String name;
    private final String email;
    private final String profileType;
    private final LocalDateTime createdAt;

    public UserResponse(String id, String name, String email,
                        String profileType, LocalDateTime createdAt) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.profileType = profileType;
        this.createdAt = createdAt;
    }

    /**
     * Maps a {@link User} entity to a safe API response (no password).
     *
     * @param user the domain entity
     * @return response DTO
     */
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getProfileType() != null ? user.getProfileType().name() : null,
                user.getCreatedAt()
        );
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getProfileType() { return profileType; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
