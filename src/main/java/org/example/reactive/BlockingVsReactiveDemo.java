package org.example.reactive;

import org.example.model.User;
import org.example.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.sql.SQLException;
import java.util.List;

/**
 * Demonstrates the difference between blocking and non-blocking I/O
 * by calling the same DAO method multiple times each way.
 *
 * <p>Run via: {@code ./gradlew runDemo}
 */
@SpringBootApplication(scanBasePackages = "org.example")
public class BlockingVsReactiveDemo implements CommandLineRunner {

    public static void main(String[] args) {
        SpringApplication.run(BlockingVsReactiveDemo.class, args);
    }

    private final UserRepository userRepository;

    public BlockingVsReactiveDemo(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public void run(String... args) {
        int calls = 5;
        System.out.println("\n=== Blocking vs Reactive I/O Demo ===\n");

        // --- Blocking: sequential calls ---
        long blockingStart = System.currentTimeMillis();
        for (int i = 0; i < calls; i++) {
            try {
                List<User> users = userRepository.findAll();
                System.out.println("[BLOCKING]  Call " + (i + 1) + " returned " + users.size() + " users"
                        + " (thread: " + Thread.currentThread().getName() + ")");
            } catch (SQLException e) {
                System.err.println("[BLOCKING]  Call " + (i + 1) + " failed: " + e.getMessage());
            }
        }
        long blockingTime = System.currentTimeMillis() - blockingStart;
        System.out.println("[BLOCKING]  Total time: " + blockingTime + " ms\n");

        // --- Reactive: concurrent calls ---
        long reactiveStart = System.currentTimeMillis();
        List<List<User>> results = Flux.range(1, calls)
                .flatMap(i ->
                        Mono.fromCallable(() -> {
                                    List<User> users = userRepository.findAll();
                                    System.out.println("[REACTIVE]  Call " + i + " returned " + users.size() + " users"
                                            + " (thread: " + Thread.currentThread().getName() + ")");
                                    return users;
                                })
                                .subscribeOn(Schedulers.boundedElastic())
                )
                .collectList()
                .block();
        long reactiveTime = System.currentTimeMillis() - reactiveStart;
        System.out.println("[REACTIVE]  Total time: " + reactiveTime + " ms\n");

        // --- Comparison ---
        System.out.println("=== Comparison ===");
        System.out.println("Blocking (sequential):  " + blockingTime + " ms");
        System.out.println("Reactive (concurrent):  " + reactiveTime + " ms");
        if (blockingTime > 0) {
            System.out.printf("Speedup: %.1fx faster with reactive%n%n",
                    (double) blockingTime / reactiveTime);
        }
    }
}
