package org.example.reactive;

import org.example.model.User;
import org.example.repository.UserRepository;
import org.example.service.UserValidationService;
import org.example.service.ValidationResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;
import java.util.Map;

/**
 * Reactive service layer demonstrating Project Reactor operators, error
 * handling, scheduler usage, and backpressure control.
 *
 * <h3>Reactive operators used:</h3>
 * <ul>
 *   <li>{@code map} — transform User to UserResponse (non-blocking, default scheduler)</li>
 *   <li>{@code flatMap} — unwrap Optional, chain async operations</li>
 *   <li>{@code filter} — exclude users below a price/threshold</li>
 *   <li>{@code zip} — combine user lookup + validation into a single response</li>
 *   <li>{@code switchIfEmpty} — fallback when no data found</li>
 * </ul>
 *
 * <h3>Error handling:</h3>
 * <ul>
 *   <li>{@code doOnError} — log errors before propagation</li>
 *   <li>{@code onErrorResume} — graceful fallback returning safe defaults</li>
 * </ul>
 *
 * <h3>Scheduler usage:</h3>
 * <ul>
 *   <li>{@code Schedulers.boundedElastic()} — offloads blocking JDBC calls</li>
 *   <li>Non-blocking operators ({@code map}, {@code filter}, {@code zip}) run on the default scheduler</li>
 * </ul>
 *
 * <h3>Backpressure:</h3>
 * <ul>
 *   <li>{@code onBackpressureBuffer} — buffers items when downstream is slow</li>
 *   <li>{@code limitRate} — requests items in controlled batches</li>
 * </ul>
 */
@Service
public class ReactiveUserService {

    private static final Logger log = LoggerFactory.getLogger(ReactiveUserService.class);

    private final UserRepository userRepository;
    private final UserValidationService validationService;

    public ReactiveUserService(UserRepository userRepository,
                               UserValidationService validationService) {
        this.userRepository = userRepository;
        this.validationService = validationService;
    }

    // ---------------------------------------------------------------
    // MONO operations (single-record)
    // ---------------------------------------------------------------

    /**
     * Finds a user by ID with error handling.
     *
     * <p>Operators: {@code flatMap}, {@code doOnError}, {@code onErrorResume}.
     * <br>Scheduler: blocking call on {@code boundedElastic}.
     *
     * @param id the user's primary key
     * @return {@code Mono<User>} — emits the user, empty if not found,
     *         or a fallback on error
     */
    public Mono<User> findById(String id) {
        return Mono.fromCallable(() -> userRepository.findById(id))
                .subscribeOn(Schedulers.boundedElastic())         // blocking call offloaded
                .flatMap(opt -> opt.map(Mono::just)               // flatMap: unwrap Optional
                        .orElse(Mono.empty()))
                .doOnError(e -> log.error("findById failed for id={}: {}", id, e.getMessage()))
                .onErrorResume(e -> Mono.empty());                // graceful fallback: empty instead of error
    }

    /**
     * Inserts a user with error logging and fallback.
     *
     * <p>Operators: {@code map}, {@code doOnError}, {@code onErrorResume}.
     *
     * @param user the user to persist
     * @return {@code Mono<User>} — the inserted user, or error
     */
    public Mono<User> insertUser(User user) {
        return Mono.fromCallable(() -> {
                    userRepository.insertUser(user);
                    return user;
                })
                .subscribeOn(Schedulers.boundedElastic())
                .doOnError(e -> log.error("insertUser failed for {}: {}", user.getName(), e.getMessage()))
                .onErrorResume(e -> Mono.error(
                        new RuntimeException("Failed to insert user: " + e.getMessage(), e)));
    }

    /**
     * Looks up a user and validates their profile in parallel, then
     * combines both results into a single response map.
     *
     * <p>Operators: {@code zip} (combines two Monos), {@code map} (transform to Map).
     * <br>Demonstrates running two independent async operations concurrently
     * and merging when both complete.
     *
     * @param id the user's primary key
     * @return {@code Mono<Map>} — combined user data + validation result
     */
    public Mono<Map<String, Object>> findUserWithValidation(String id) {
        Mono<User> userMono = Mono.fromCallable(() -> userRepository.findById(id))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(opt -> opt.map(Mono::just)
                        .orElse(Mono.error(new RuntimeException("User not found: " + id))));

        Mono<ValidationResult> validationMono = Mono.fromCallable(() -> validationService.validate(id))
                .subscribeOn(Schedulers.boundedElastic());

        // zip: waits for both Monos, then combines them on the default scheduler
        return Mono.zip(userMono, validationMono)
                .map(tuple -> Map.of(                             // map: transform tuple to response
                        "user", UserResponse.from(tuple.getT1()),
                        "validation", tuple.getT2()
                ))
                .doOnError(e -> log.error("findUserWithValidation failed for id={}: {}", id, e.getMessage()))
                .onErrorResume(e -> Mono.error(
                        new RuntimeException(e.getMessage(), e)));
    }

    /**
     * Updates a user's email with error handling.
     *
     * <p>Operators: {@code map}, {@code doOnError}, {@code onErrorResume}.
     *
     * @param id       user ID
     * @param newEmail new email address
     * @return {@code Mono<Boolean>} — true if updated, false as fallback on error
     */
    public Mono<Boolean> updateEmail(String id, String newEmail) {
        return Mono.fromCallable(() -> userRepository.updateEmail(id, newEmail))
                .subscribeOn(Schedulers.boundedElastic())
                .doOnError(e -> log.error("updateEmail failed for id={}: {}", id, e.getMessage()))
                .onErrorResume(e -> Mono.just(false));            // fallback: return false
    }

    /**
     * Validates a user's profile completeness.
     *
     * @param userId the user's primary key
     * @return {@code Mono<ValidationResult>}
     */
    public Mono<ValidationResult> validateUser(String userId) {
        return Mono.fromCallable(() -> validationService.validate(userId))
                .subscribeOn(Schedulers.boundedElastic())
                .doOnError(e -> log.error("validateUser failed for id={}: {}", userId, e.getMessage()))
                .onErrorResume(e -> Mono.empty());
    }

    // ---------------------------------------------------------------
    // FLUX operations (collections) — with backpressure handling
    // ---------------------------------------------------------------

    /**
     * Returns all users as a reactive stream with backpressure control.
     *
     * <p>Operators: {@code flatMapMany}, {@code map}, {@code onBackpressureBuffer}.
     * <br>Blocking JDBC on {@code boundedElastic}; map + backpressure on default scheduler.
     *
     * @return {@code Flux<User>} — all users, buffered for slow consumers
     */
    public Flux<User> findAll() {
        return Mono.fromCallable(() -> userRepository.findAll())
                .subscribeOn(Schedulers.boundedElastic())         // blocking: elastic
                .flatMapMany(Flux::fromIterable)                  // flatMapMany: List → Flux
                .onBackpressureBuffer(100)                        // backpressure: buffer up to 100
                .doOnError(e -> log.error("findAll failed: {}", e.getMessage()))
                .onErrorResume(e -> Flux.empty());
    }

    /**
     * Finds users by name with backpressure rate limiting.
     *
     * <p>Operators: {@code flatMapMany}, {@code limitRate}.
     *
     * @param name display name to search for
     * @return {@code Flux<User>} — rate-limited stream of matching users
     */
    public Flux<User> findAllByName(String name) {
        return Mono.fromCallable(() -> userRepository.findAllByName(name))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMapMany(Flux::fromIterable)
                .limitRate(10)                                    // backpressure: request 10 at a time
                .doOnError(e -> log.error("findAllByName failed for name={}: {}", name, e.getMessage()))
                .onErrorResume(e -> Flux.empty());
    }

    /**
     * Searches and filters users — demonstrates {@code filter} operator.
     *
     * <p>Operators: {@code flatMapMany}, {@code filter}, {@code map},
     * {@code onBackpressureBuffer}, {@code limitRate}.
     * <br>Blocking on {@code boundedElastic}; filter + map on default scheduler.
     *
     * @param excludeUserId searching user's ID (excluded)
     * @param searchQuery   space-separated search terms
     * @return {@code Flux<User>} — filtered, backpressure-controlled stream
     */
    public Flux<User> searchByName(String excludeUserId, String searchQuery) {
        return Mono.fromCallable(() -> userRepository.searchByName(excludeUserId, searchQuery))
                .subscribeOn(Schedulers.boundedElastic())         // blocking: elastic
                .flatMapMany(Flux::fromIterable)                  // flatMapMany: List → Flux
                .filter(user -> user.getName() != null            // filter: skip users with null names
                        && !user.getName().isBlank())
                .onBackpressureBuffer(50)                         // backpressure: buffer 50
                .limitRate(10)                                    // backpressure: demand 10 at a time
                .doOnError(e -> log.error("searchByName failed: {}", e.getMessage()))
                .onErrorResume(e -> Flux.empty());                // fallback: empty stream
    }

    /**
     * Returns all users with their validation status combined using {@code flatMap}.
     *
     * <p>For each user, performs a validation call (blocking, offloaded to elastic)
     * and merges user + validation into a single Map.
     *
     * <p>Operators: {@code flatMap} (per-element async), {@code zip}, {@code map},
     * {@code onBackpressureBuffer}.
     *
     * @return {@code Flux<Map>} — each element is a user + their validation
     */
    public Flux<Map<String, Object>> findAllWithValidation() {
        return findAll()
                .flatMap(user -> {                                // flatMap: async per user
                    Mono<ValidationResult> validation = Mono.fromCallable(
                                    () -> validationService.validate(user.getId()))
                            .subscribeOn(Schedulers.boundedElastic());

                    return Mono.zip(                              // zip: combine user + validation
                            Mono.just(user), validation
                    ).map(tuple -> Map.<String, Object>of(        // map: transform to response
                            "user", UserResponse.from(tuple.getT1()),
                            "validation", tuple.getT2()
                    ));
                })
                .onBackpressureBuffer(50)
                .doOnError(e -> log.error("findAllWithValidation failed: {}", e.getMessage()))
                .onErrorResume(e -> Flux.empty());
    }
}
