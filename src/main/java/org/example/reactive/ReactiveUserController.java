package org.example.reactive;

import org.example.service.ValidationResult;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * REST controller exposing reactive user endpoints.
 *
 * <p>Demonstrates all reactive patterns from {@link ReactiveUserService}:
 * operators ({@code map}, {@code flatMap}, {@code filter}, {@code zip}),
 * error handling ({@code doOnError}, {@code onErrorResume}),
 * scheduler offloading, and backpressure ({@code onBackpressureBuffer}, {@code limitRate}).
 */
@RestController
@RequestMapping("/api/users")
public class ReactiveUserController {

    private final ReactiveUserService reactiveService;

    public ReactiveUserController(ReactiveUserService reactiveService) {
        this.reactiveService = reactiveService;
    }

    /**
     * All users — backpressure-buffered stream.
     * <br>{@code GET /api/users}
     */
    @GetMapping
    public Flux<UserResponse> getAll() {
        return reactiveService.findAll()
                .map(UserResponse::from);
    }

    /**
     * Single user by ID — 404 via {@code switchIfEmpty} if not found.
     * <br>{@code GET /api/users/{id}}
     */
    @GetMapping("/{id}")
    public Mono<UserResponse> getById(@PathVariable String id) {
        return reactiveService.findById(id)
                .map(UserResponse::from)
                .switchIfEmpty(Mono.error(
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + id)));
    }

    /**
     * Find by exact name — rate-limited stream.
     * <br>{@code GET /api/users/name/{name}}
     */
    @GetMapping("/name/{name}")
    public Flux<UserResponse> getByName(@PathVariable String name) {
        return reactiveService.findAllByName(name)
                .map(UserResponse::from);
    }

    /**
     * ILIKE search — filtered + backpressure-controlled.
     * <br>{@code GET /api/users/search?q=term&excludeId=id}
     */
    @GetMapping("/search")
    public Flux<UserResponse> search(@RequestParam String q,
                                     @RequestParam(defaultValue = "") String excludeId) {
        return reactiveService.searchByName(excludeId, q)
                .map(UserResponse::from);
    }

    /**
     * Update email — fallback returns false on error.
     * <br>{@code PUT /api/users/{id}/email?newEmail=addr}
     */
    @PutMapping("/{id}/email")
    public Mono<String> updateEmail(@PathVariable String id,
                                    @RequestParam String newEmail) {
        return reactiveService.updateEmail(id, newEmail)
                .map(updated -> updated ? "Email updated." : "No user found with ID: " + id);
    }

    /**
     * Validate profile completeness.
     * <br>{@code GET /api/users/{id}/validate}
     */
    @GetMapping("/{id}/validate")
    public Mono<ValidationResult> validate(@PathVariable String id) {
        return reactiveService.validateUser(id);
    }

    /**
     * User + validation combined via {@code zip} — two async calls merged.
     * <br>{@code GET /api/users/{id}/full}
     */
    @GetMapping("/{id}/full")
    public Mono<Map<String, Object>> getFullProfile(@PathVariable String id) {
        return reactiveService.findUserWithValidation(id);
    }

    /**
     * All users with their validation status — {@code flatMap} + {@code zip} per user.
     * <br>{@code GET /api/users/all-validated}
     */
    @GetMapping("/all-validated")
    public Flux<Map<String, Object>> getAllValidated() {
        return reactiveService.findAllWithValidation();
    }
}
