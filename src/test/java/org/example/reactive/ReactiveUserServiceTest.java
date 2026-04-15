package org.example.reactive;

import org.example.model.ProfileType;
import org.example.model.User;
import org.example.repository.UserRepository;
import org.example.service.UserValidationService;
import org.example.service.ValidationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.test.StepVerifier;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.*;

import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link ReactiveUserService}.
 * Covers reactive operators, error handling fallbacks, and backpressure behavior.
 */
@ExtendWith(MockitoExtension.class)
class ReactiveUserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserValidationService validationService;

    private ReactiveUserService reactiveService;

    @BeforeEach
    void setUp() {
        reactiveService = new ReactiveUserService(userRepository, validationService);
    }

    private User sampleUser(String id, String name) {
        return new User(id, name, name.toLowerCase() + "@example.com",
                ProfileType.INDIVIDUAL, "hashedpw", LocalDateTime.now());
    }

    // --- findById: flatMap + doOnError + onErrorResume ---

    @Test
    void findById_existing_emitsUser() throws SQLException {
        when(userRepository.findById("id-1")).thenReturn(Optional.of(sampleUser("id-1", "Alice")));

        StepVerifier.create(reactiveService.findById("id-1"))
                .expectNextMatches(u -> "Alice".equals(u.getName()))
                .verifyComplete();
    }

    @Test
    void findById_notFound_completesEmpty() throws SQLException {
        when(userRepository.findById("missing")).thenReturn(Optional.empty());

        StepVerifier.create(reactiveService.findById("missing"))
                .verifyComplete();
    }

    @Test
    void findById_dbError_fallsBackToEmpty() throws SQLException {
        when(userRepository.findById("err")).thenThrow(new SQLException("connection lost"));

        StepVerifier.create(reactiveService.findById("err"))
                .verifyComplete();
    }

    // --- insertUser: map + doOnError + onErrorResume ---

    @Test
    void insertUser_success_emitsUser() throws SQLException {
        User user = sampleUser("id-2", "Bob");
        when(userRepository.insertUser(user)).thenReturn(true);

        StepVerifier.create(reactiveService.insertUser(user))
                .expectNextMatches(u -> "Bob".equals(u.getName()))
                .verifyComplete();
    }

    @Test
    void insertUser_dbError_emitsWrappedError() throws SQLException {
        User user = sampleUser("id-3", "Carol");
        when(userRepository.insertUser(user)).thenThrow(new SQLException("duplicate"));

        StepVerifier.create(reactiveService.insertUser(user))
                .expectErrorMatches(e -> e instanceof RuntimeException
                        && e.getMessage().contains("Failed to insert user"))
                .verify();
    }

    // --- findUserWithValidation: zip + map ---

    @Test
    void findUserWithValidation_combinesBoth() throws SQLException {
        User user = sampleUser("id-4", "Dave");
        ValidationResult vr = new ValidationResult(
                List.of("NAME", "EMAIL", "PASSWORD", "PROFILE_TYPE"), List.of(), true);
        when(userRepository.findById("id-4")).thenReturn(Optional.of(user));
        when(validationService.validate("id-4")).thenReturn(vr);

        StepVerifier.create(reactiveService.findUserWithValidation("id-4"))
                .expectNextMatches(map -> {
                    UserResponse ur = (UserResponse) map.get("user");
                    ValidationResult v = (ValidationResult) map.get("validation");
                    return "Dave".equals(ur.getName()) && v.isComplete();
                })
                .verifyComplete();
    }

    @Test
    void findUserWithValidation_userNotFound_emitsError() throws SQLException {
        when(userRepository.findById("missing")).thenReturn(Optional.empty());

        StepVerifier.create(reactiveService.findUserWithValidation("missing"))
                .expectErrorMatches(e -> e.getMessage().contains("User not found"))
                .verify();
    }

    // --- updateEmail: doOnError + onErrorResume(false) ---

    @Test
    void updateEmail_success_emitsTrue() throws SQLException {
        when(userRepository.updateEmail("id-5", "new@example.com")).thenReturn(true);

        StepVerifier.create(reactiveService.updateEmail("id-5", "new@example.com"))
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    void updateEmail_dbError_fallsBackToFalse() throws SQLException {
        when(userRepository.updateEmail("err", "x@example.com")).thenThrow(new SQLException("fail"));

        StepVerifier.create(reactiveService.updateEmail("err", "x@example.com"))
                .expectNext(false)
                .verifyComplete();
    }

    // --- validateUser: doOnError + onErrorResume(empty) ---

    @Test
    void validateUser_complete() throws SQLException {
        ValidationResult vr = new ValidationResult(
                List.of("NAME", "EMAIL", "PASSWORD", "PROFILE_TYPE"), List.of(), true);
        when(validationService.validate("id-6")).thenReturn(vr);

        StepVerifier.create(reactiveService.validateUser("id-6"))
                .expectNextMatches(ValidationResult::isComplete)
                .verifyComplete();
    }

    @Test
    void validateUser_error_fallsBackToEmpty() throws SQLException {
        when(validationService.validate("err")).thenThrow(new NoSuchElementException("not found"));

        StepVerifier.create(reactiveService.validateUser("err"))
                .verifyComplete();
    }

    // --- findAll: flatMapMany + onBackpressureBuffer + onErrorResume ---

    @Test
    void findAll_emitsAll() throws SQLException {
        when(userRepository.findAll()).thenReturn(new ArrayList<>(
                List.of(sampleUser("1", "Alice"), sampleUser("2", "Bob"))));

        StepVerifier.create(reactiveService.findAll())
                .expectNextMatches(u -> "Alice".equals(u.getName()))
                .expectNextMatches(u -> "Bob".equals(u.getName()))
                .verifyComplete();
    }

    @Test
    void findAll_dbError_fallsBackToEmpty() throws SQLException {
        when(userRepository.findAll()).thenThrow(new SQLException("timeout"));

        StepVerifier.create(reactiveService.findAll())
                .verifyComplete();
    }

    // --- findAllByName: limitRate + onErrorResume ---

    @Test
    void findAllByName_emitsMatches() throws SQLException {
        when(userRepository.findAllByName("Sam")).thenReturn(new ArrayList<>(
                List.of(sampleUser("1", "Sam"), sampleUser("2", "Sam"))));

        StepVerifier.create(reactiveService.findAllByName("Sam"))
                .expectNextCount(2)
                .verifyComplete();
    }

    @Test
    void findAllByName_dbError_fallsBackToEmpty() throws SQLException {
        when(userRepository.findAllByName("err")).thenThrow(new SQLException("fail"));

        StepVerifier.create(reactiveService.findAllByName("err"))
                .verifyComplete();
    }

    // --- searchByName: filter + onBackpressureBuffer + limitRate ---

    @Test
    void searchByName_filtersNullAndBlankNames() throws SQLException {
        User good = sampleUser("1", "Alice Smith");
        User nullName = new User("2", null, "x@example.com",
                ProfileType.ADMIN, "pw", LocalDateTime.now());
        User blankName = new User("3", "   ", "y@example.com",
                ProfileType.ADMIN, "pw", LocalDateTime.now());
        when(userRepository.searchByName("self", "alice")).thenReturn(
                new ArrayList<>(List.of(good, nullName, blankName)));

        StepVerifier.create(reactiveService.searchByName("self", "alice"))
                .expectNextMatches(u -> "Alice Smith".equals(u.getName()))
                .verifyComplete();
    }

    @Test
    void searchByName_dbError_fallsBackToEmpty() throws SQLException {
        when(userRepository.searchByName("self", "err")).thenThrow(new SQLException("fail"));

        StepVerifier.create(reactiveService.searchByName("self", "err"))
                .verifyComplete();
    }

    // --- findAllWithValidation: flatMap + zip + map + onBackpressureBuffer ---

    @Test
    void findAllWithValidation_combinesEach() throws SQLException {
        User alice = sampleUser("1", "Alice");
        ValidationResult vr = new ValidationResult(
                List.of("NAME", "EMAIL", "PASSWORD", "PROFILE_TYPE"), List.of(), true);
        when(userRepository.findAll()).thenReturn(new ArrayList<>(List.of(alice)));
        when(validationService.validate("1")).thenReturn(vr);

        StepVerifier.create(reactiveService.findAllWithValidation())
                .expectNextMatches(map -> {
                    UserResponse ur = (UserResponse) map.get("user");
                    ValidationResult v = (ValidationResult) map.get("validation");
                    return "Alice".equals(ur.getName()) && v.isComplete();
                })
                .verifyComplete();
    }

    @Test
    void findAllWithValidation_empty() throws SQLException {
        when(userRepository.findAll()).thenReturn(new ArrayList<>());

        StepVerifier.create(reactiveService.findAllWithValidation())
                .verifyComplete();
    }
}
