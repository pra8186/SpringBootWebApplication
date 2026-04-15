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
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link UserValidationService}.
 * Uses Mockito to mock {@link UserRepository} — no database needed.
 */
@ExtendWith(MockitoExtension.class)
class UserValidationServiceTest {

    @Mock
    private UserRepository userRepository;

    private UserValidationService validationService;

    private static final Set<String> REQUIRED = Set.of("NAME", "EMAIL", "PASSWORD", "PROFILE_TYPE");

    @BeforeEach
    void setUp() {
        validationService = new UserValidationService(userRepository, REQUIRED);
    }

    private User fullUser() {
        return new User("id-1", "Alice", "alice@example.com",
                ProfileType.INDIVIDUAL, "hashedpw", LocalDateTime.now());
    }

    // --- validate: complete user ---

    @Test
    void validate_completeUser_isComplete() throws SQLException {
        when(userRepository.findById("id-1")).thenReturn(Optional.of(fullUser()));

        ValidationResult result = validationService.validate("id-1");

        assertTrue(result.isComplete());
        assertTrue(result.getMissingTypes().isEmpty());
        assertEquals(4, result.getPresentTypes().size());
        assertTrue(result.getPresentTypes().containsAll(REQUIRED));
    }

    // --- validate: missing name ---

    @Test
    void validate_missingName_reportsNameMissing() throws SQLException {
        User user = new User("id-2", null, "bob@example.com",
                ProfileType.ADMIN, "hashedpw", LocalDateTime.now());
        when(userRepository.findById("id-2")).thenReturn(Optional.of(user));

        ValidationResult result = validationService.validate("id-2");

        assertFalse(result.isComplete());
        assertTrue(result.getMissingTypes().contains("NAME"));
        assertFalse(result.getPresentTypes().contains("NAME"));
    }

    // --- validate: blank name treated as missing ---

    @Test
    void validate_blankName_treatedAsMissing() throws SQLException {
        User user = new User("id-3", "   ", "c@example.com",
                ProfileType.INDIVIDUAL, "hashedpw", LocalDateTime.now());
        when(userRepository.findById("id-3")).thenReturn(Optional.of(user));

        ValidationResult result = validationService.validate("id-3");

        assertFalse(result.isComplete());
        assertTrue(result.getMissingTypes().contains("NAME"));
    }

    // --- validate: missing email ---

    @Test
    void validate_missingEmail_reportsEmailMissing() throws SQLException {
        User user = new User("id-4", "Dave", null,
                ProfileType.TAX_PREPARER, "hashedpw", LocalDateTime.now());
        when(userRepository.findById("id-4")).thenReturn(Optional.of(user));

        ValidationResult result = validationService.validate("id-4");

        assertFalse(result.isComplete());
        assertTrue(result.getMissingTypes().contains("EMAIL"));
        assertTrue(result.getPresentTypes().contains("NAME"));
    }

    // --- validate: missing password ---

    @Test
    void validate_missingPassword_reportsPasswordMissing() throws SQLException {
        User user = new User("id-5", "Eve", "eve@example.com",
                ProfileType.INDIVIDUAL, "", LocalDateTime.now());
        when(userRepository.findById("id-5")).thenReturn(Optional.of(user));

        ValidationResult result = validationService.validate("id-5");

        assertFalse(result.isComplete());
        assertTrue(result.getMissingTypes().contains("PASSWORD"));
    }

    // --- validate: missing profile type ---

    @Test
    void validate_missingProfileType_reportsProfileTypeMissing() throws SQLException {
        User user = new User("id-6", "Frank", "frank@example.com",
                null, "hashedpw", LocalDateTime.now());
        when(userRepository.findById("id-6")).thenReturn(Optional.of(user));

        ValidationResult result = validationService.validate("id-6");

        assertFalse(result.isComplete());
        assertTrue(result.getMissingTypes().contains("PROFILE_TYPE"));
    }

    // --- validate: multiple missing ---

    @Test
    void validate_multipleMissing_reportsAll() throws SQLException {
        User user = new User("id-7", null, null,
                null, null, LocalDateTime.now());
        when(userRepository.findById("id-7")).thenReturn(Optional.of(user));

        ValidationResult result = validationService.validate("id-7");

        assertFalse(result.isComplete());
        assertEquals(4, result.getMissingTypes().size());
        assertTrue(result.getPresentTypes().isEmpty());
    }

    // --- validate: user not found ---

    @Test
    void validate_userNotFound_throwsException() throws SQLException {
        when(userRepository.findById("missing")).thenReturn(Optional.empty());

        assertThrows(NoSuchElementException.class,
                () -> validationService.validate("missing"));
    }

    // --- getRequiredTypes ---

    @Test
    void getRequiredTypes_returnsConfiguredSet() {
        assertEquals(REQUIRED, validationService.getRequiredTypes());
    }

    // --- custom required types ---

    @Test
    void validate_customRequiredTypes_onlyChecksConfigured() throws SQLException {
        Set<String> customRequired = Set.of("NAME", "EMAIL");
        UserValidationService customService = new UserValidationService(userRepository, customRequired);

        User user = new User("id-8", "Grace", "grace@example.com",
                null, null, LocalDateTime.now());
        when(userRepository.findById("id-8")).thenReturn(Optional.of(user));

        ValidationResult result = customService.validate("id-8");

        assertTrue(result.isComplete());
        assertTrue(result.getMissingTypes().isEmpty());
    }
}
