package org.example.service;

import org.example.model.ProfileType;
import org.example.model.User;
import org.example.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link UserService} sort operations.
 * Uses Mockito to mock {@link UserRepository}.
 */
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    private UserService service;

    @BeforeEach
    void setUp() {
        service = new UserService(userRepository);
    }

    private List<User> sampleUsers() {
        List<User> users = new ArrayList<>();
        users.add(new User("1", "Charlie", "c@example.com",
                ProfileType.ADMIN, "pw", LocalDateTime.of(2025, 1, 1, 0, 0)));
        users.add(new User("2", "Alice", "a@example.com",
                ProfileType.INDIVIDUAL, "pw", LocalDateTime.of(2026, 6, 15, 12, 0)));
        users.add(new User("3", "Bob", "b@example.com",
                ProfileType.TAX_PREPARER, "pw", LocalDateTime.of(2025, 6, 1, 0, 0)));
        return users;
    }

    // --- sortByDateDesc ---

    @Test
    void getAllUsersSortedByDateDesc_returnsNewestFirst() throws SQLException {
        when(userRepository.findAll()).thenReturn(sampleUsers());

        List<User> result = service.getAllUsersSortedByDateDesc();

        assertEquals(3, result.size());
        assertEquals("Alice", result.get(0).getName());
        assertEquals("Bob", result.get(1).getName());
        assertEquals("Charlie", result.get(2).getName());
    }

    @Test
    void getAllUsersSortedByDateDesc_emptyList() throws SQLException {
        when(userRepository.findAll()).thenReturn(new ArrayList<>());

        List<User> result = service.getAllUsersSortedByDateDesc();

        assertTrue(result.isEmpty());
    }

    @Test
    void getAllUsersSortedByDateDesc_singleUser() throws SQLException {
        List<User> single = new ArrayList<>();
        single.add(new User("1", "Solo", "s@example.com",
                ProfileType.ADMIN, "pw", LocalDateTime.now()));
        when(userRepository.findAll()).thenReturn(single);

        List<User> result = service.getAllUsersSortedByDateDesc();

        assertEquals(1, result.size());
        assertEquals("Solo", result.get(0).getName());
    }

    // --- sortByName ---

    @Test
    void getAllUsersSortedByName_returnsAlphabetical() throws SQLException {
        when(userRepository.findAll()).thenReturn(sampleUsers());

        List<User> result = service.getAllUsersSortedByName();

        assertEquals(3, result.size());
        assertEquals("Alice", result.get(0).getName());
        assertEquals("Bob", result.get(1).getName());
        assertEquals("Charlie", result.get(2).getName());
    }

    @Test
    void getAllUsersSortedByName_caseInsensitive() throws SQLException {
        List<User> users = new ArrayList<>();
        users.add(new User("1", "bob", "b@example.com",
                ProfileType.ADMIN, "pw", LocalDateTime.now()));
        users.add(new User("2", "Alice", "a@example.com",
                ProfileType.INDIVIDUAL, "pw", LocalDateTime.now()));
        when(userRepository.findAll()).thenReturn(users);

        List<User> result = service.getAllUsersSortedByName();

        assertEquals("Alice", result.get(0).getName());
        assertEquals("bob", result.get(1).getName());
    }

    @Test
    void getAllUsersSortedByName_emptyList() throws SQLException {
        when(userRepository.findAll()).thenReturn(new ArrayList<>());

        List<User> result = service.getAllUsersSortedByName();

        assertTrue(result.isEmpty());
    }
}
