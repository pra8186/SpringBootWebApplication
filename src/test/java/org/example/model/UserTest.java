package org.example.model;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the {@link User} domain model.
 */
class UserTest {

    @Test
    void dbConstructor_preservesAllFields() {
        LocalDateTime ts = LocalDateTime.of(2026, 4, 10, 9, 0);
        User user = new User("id-1", "Alice", "alice@example.com",
                ProfileType.INDIVIDUAL, "hashed", ts);

        assertEquals("id-1", user.getId());
        assertEquals("Alice", user.getName());
        assertEquals("alice@example.com", user.getEmail());
        assertEquals(ProfileType.INDIVIDUAL, user.getProfileType());
        assertEquals("hashed", user.getPassword());
        assertEquals(ts, user.getCreatedAt());
    }

    @Test
    void toString_containsKeyFields() {
        User user = new User("id-2", "Bob", "bob@example.com",
                ProfileType.ADMIN, "pw", LocalDateTime.now());

        String str = user.toString();
        assertTrue(str.contains("Bob"));
        assertTrue(str.contains("bob@example.com"));
        assertTrue(str.contains("id-2"));
        assertTrue(str.contains("ADMIN"));
    }

    @Test
    void factoryConstructor_generatesUuidAndTimestamp() {
        User user = UserFactory.createUser("Carol", "carol@example.com",
                ProfileType.TAX_PREPARER, "password123");

        assertNotNull(user.getId());
        assertFalse(user.getId().isBlank());
        assertNotNull(user.getCreatedAt());
        assertEquals("Carol", user.getName());
    }
}
