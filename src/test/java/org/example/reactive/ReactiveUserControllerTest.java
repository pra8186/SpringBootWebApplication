package org.example.reactive;

import org.example.model.ProfileType;
import org.example.model.User;
import org.example.service.ValidationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link ReactiveUserController} using {@link WebTestClient}.
 * Mocks the service layer — no database or Spring context needed.
 */
@ExtendWith(MockitoExtension.class)
class ReactiveUserControllerTest {

    @Mock
    private ReactiveUserService reactiveService;

    private WebTestClient webClient;

    @BeforeEach
    void setUp() {
        ReactiveUserController controller = new ReactiveUserController(reactiveService);
        webClient = WebTestClient.bindToController(controller).build();
    }

    private User sampleUser(String id, String name) {
        return new User(id, name, name.toLowerCase() + "@example.com",
                ProfileType.INDIVIDUAL, "hashedpw", LocalDateTime.of(2026, 1, 1, 0, 0));
    }

    // --- GET /api/users ---

    @Test
    void getAll_returnsUserList() {
        when(reactiveService.findAll()).thenReturn(
                Flux.just(sampleUser("1", "Alice"), sampleUser("2", "Bob")));

        webClient.get().uri("/api/users")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(UserResponse.class)
                .hasSize(2);
    }

    @Test
    void getAll_empty_returnsEmptyList() {
        when(reactiveService.findAll()).thenReturn(Flux.empty());

        webClient.get().uri("/api/users")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(UserResponse.class)
                .hasSize(0);
    }

    // --- GET /api/users/{id} ---

    @Test
    void getById_found_returnsUser() {
        when(reactiveService.findById("id-1")).thenReturn(Mono.just(sampleUser("id-1", "Alice")));

        webClient.get().uri("/api/users/id-1")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.name").isEqualTo("Alice")
                .jsonPath("$.email").isEqualTo("alice@example.com")
                .jsonPath("$.profileType").isEqualTo("INDIVIDUAL")
                .jsonPath("$.id").isEqualTo("id-1");
    }

    @Test
    void getById_notFound_returns404() {
        when(reactiveService.findById("missing")).thenReturn(Mono.empty());

        webClient.get().uri("/api/users/missing")
                .exchange()
                .expectStatus().isNotFound();
    }

    // --- GET /api/users/name/{name} ---

    @Test
    void getByName_returnsMatches() {
        when(reactiveService.findAllByName("Sam")).thenReturn(
                Flux.just(sampleUser("1", "Sam"), sampleUser("2", "Sam")));

        webClient.get().uri("/api/users/name/Sam")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(UserResponse.class)
                .hasSize(2);
    }

    @Test
    void getByName_noMatch_returnsEmpty() {
        when(reactiveService.findAllByName("Nobody")).thenReturn(Flux.empty());

        webClient.get().uri("/api/users/name/Nobody")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(UserResponse.class)
                .hasSize(0);
    }

    // --- GET /api/users/search ---

    @Test
    void search_returnsResults() {
        when(reactiveService.searchByName("self", "alice")).thenReturn(
                Flux.just(sampleUser("1", "Alice Smith")));

        webClient.get().uri("/api/users/search?q=alice&excludeId=self")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(UserResponse.class)
                .hasSize(1);
    }

    @Test
    void search_defaultExcludeId() {
        when(reactiveService.searchByName("", "bob")).thenReturn(
                Flux.just(sampleUser("1", "Bob")));

        webClient.get().uri("/api/users/search?q=bob")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(UserResponse.class)
                .hasSize(1);
    }

    // --- PUT /api/users/{id}/email ---

    @Test
    void updateEmail_success_returnsMessage() {
        when(reactiveService.updateEmail("id-1", "new@example.com")).thenReturn(Mono.just(true));

        webClient.put().uri("/api/users/id-1/email?newEmail=new@example.com")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .isEqualTo("Email updated.");
    }

    @Test
    void updateEmail_notFound_returnsMessage() {
        when(reactiveService.updateEmail("no-id", "x@example.com")).thenReturn(Mono.just(false));

        webClient.put().uri("/api/users/no-id/email?newEmail=x@example.com")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .isEqualTo("No user found with ID: no-id");
    }

    // --- GET /api/users/{id}/validate ---

    @Test
    void validate_complete_returnsResult() {
        ValidationResult vr = new ValidationResult(
                List.of("NAME", "EMAIL", "PASSWORD", "PROFILE_TYPE"), List.of(), true);
        when(reactiveService.validateUser("id-1")).thenReturn(Mono.just(vr));

        webClient.get().uri("/api/users/id-1/validate")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.complete").isEqualTo(true)
                .jsonPath("$.missingTypes").isEmpty();
    }

    @Test
    void validate_incomplete_returnsResult() {
        ValidationResult vr = new ValidationResult(
                List.of("NAME"), List.of("EMAIL", "PASSWORD", "PROFILE_TYPE"), false);
        when(reactiveService.validateUser("id-2")).thenReturn(Mono.just(vr));

        webClient.get().uri("/api/users/id-2/validate")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.complete").isEqualTo(false)
                .jsonPath("$.missingTypes.length()").isEqualTo(3);
    }

    // --- GET /api/users/{id}/full ---

    @Test
    void getFullProfile_returnsCombined() {
        UserResponse ur = UserResponse.from(sampleUser("id-3", "Dave"));
        ValidationResult vr = new ValidationResult(
                List.of("NAME", "EMAIL", "PASSWORD", "PROFILE_TYPE"), List.of(), true);
        when(reactiveService.findUserWithValidation("id-3")).thenReturn(
                Mono.just(Map.of("user", ur, "validation", vr)));

        webClient.get().uri("/api/users/id-3/full")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.user.name").isEqualTo("Dave")
                .jsonPath("$.validation.complete").isEqualTo(true);
    }

    // --- GET /api/users/all-validated ---

    @Test
    void getAllValidated_returnsList() {
        UserResponse ur = UserResponse.from(sampleUser("1", "Eve"));
        ValidationResult vr = new ValidationResult(
                List.of("NAME", "EMAIL"), List.of("PASSWORD", "PROFILE_TYPE"), false);
        when(reactiveService.findAllWithValidation()).thenReturn(
                Flux.just(Map.of("user", ur, "validation", vr)));

        webClient.get().uri("/api/users/all-validated")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(Map.class)
                .hasSize(1);
    }

    @Test
    void getAllValidated_empty_returnsEmptyList() {
        when(reactiveService.findAllWithValidation()).thenReturn(Flux.empty());

        webClient.get().uri("/api/users/all-validated")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(Map.class)
                .hasSize(0);
    }
}
