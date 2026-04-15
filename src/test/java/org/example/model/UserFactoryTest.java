package org.example.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link UserFactory}.
 */
class UserFactoryTest {

    @Test
    void createUser_hashesPassword() {
        User user = UserFactory.createUser("Alice", "a@example.com",
                ProfileType.INDIVIDUAL, "password123");

        assertNotEquals("password123", user.getPassword());
        assertTrue(user.getPassword().startsWith("$2a$"));
    }

    @Test
    void createUser_generatesUniqueIds() {
        User u1 = UserFactory.createUser("A", "a@example.com", ProfileType.ADMIN, "pw1");
        User u2 = UserFactory.createUser("B", "b@example.com", ProfileType.ADMIN, "pw2");

        assertNotEquals(u1.getId(), u2.getId());
    }

    @Test
    void createUser_setsAllFields() {
        User user = UserFactory.createUser("Bob", "bob@example.com",
                ProfileType.TAX_PREPARER, "secret");

        assertEquals("Bob", user.getName());
        assertEquals("bob@example.com", user.getEmail());
        assertEquals(ProfileType.TAX_PREPARER, user.getProfileType());
        assertNotNull(user.getCreatedAt());
    }
}
