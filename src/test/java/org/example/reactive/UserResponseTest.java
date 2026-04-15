package org.example.reactive;

import org.example.model.ProfileType;
import org.example.model.User;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link UserResponse}.
 */
class UserResponseTest {

    @Test
    void from_mapsAllFields() {
        LocalDateTime ts = LocalDateTime.of(2026, 4, 10, 9, 0);
        User user = new User("id-1", "Alice", "alice@example.com",
                ProfileType.INDIVIDUAL, "secret", ts);

        UserResponse response = UserResponse.from(user);

        assertEquals("id-1", response.getId());
        assertEquals("Alice", response.getName());
        assertEquals("alice@example.com", response.getEmail());
        assertEquals("INDIVIDUAL", response.getProfileType());
        assertEquals(ts, response.getCreatedAt());
    }

    @Test
    void from_nullProfileType_mapsToNull() {
        User user = new User("id-2", "Bob", "bob@example.com",
                null, "secret", LocalDateTime.now());

        UserResponse response = UserResponse.from(user);

        assertNull(response.getProfileType());
    }

    @Test
    void from_excludesPassword() {
        User user = new User("id-3", "Carol", "carol@example.com",
                ProfileType.ADMIN, "supersecret", LocalDateTime.now());

        UserResponse response = UserResponse.from(user);

        // UserResponse has no getPassword — password is excluded by design
        assertEquals("Carol", response.getName());
        assertEquals("ADMIN", response.getProfileType());
    }
}
