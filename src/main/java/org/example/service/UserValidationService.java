package org.example.service;

import org.example.model.User;
import org.example.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.util.*;

/**
 * Validates whether a user has all required record fields populated.
 *
 * <p>The set of required record types is loaded from
 * {@code app.validation.required-types} in {@code application.properties}
 * and injected via constructor at startup. To change the validation rules,
 * edit the property — no code change needed.
 *
 * <p>Uses Java {@link Set} difference to compute missing items.
 * Registered as a Spring bean via {@code @Service}; dependencies are
 * provided via constructor injection (not field injection).
 */
@Service
public class UserValidationService {

    private final UserRepository userRepository;
    private final Set<String> requiredTypes;

    /**
     * Constructor injection — Spring supplies the repository and the
     * required types set (loaded from {@code application.properties}
     * via the {@code requiredTypes} bean in {@code AppConfig}).
     *
     * @param userRepository the DAO for user data access
     * @param requiredTypes  set of required record type names from config
     */
    public UserValidationService(UserRepository userRepository, Set<String> requiredTypes) {
        this.userRepository = userRepository;
        this.requiredTypes = requiredTypes;
    }

    /**
     * Validates whether the user identified by {@code userId} has all
     * required record fields populated.
     *
     * <p>Computes the set of present types from the user's actual data,
     * then uses {@link Set} difference ({@code requiredTypes - present})
     * to find missing types.
     *
     * @param userId the user's primary key
     * @return a {@link ValidationResult} with present types, missing types,
     *         and a completeness flag
     * @throws SQLException           if the database query fails
     * @throws NoSuchElementException if no user exists with the given ID
     */
    public ValidationResult validate(String userId) throws SQLException {
        Optional<User> optUser = userRepository.findById(userId);
        if (optUser.isEmpty()) {
            throw new NoSuchElementException("User not found: " + userId);
        }

        User user = optUser.get();
        Set<String> present = new LinkedHashSet<>();

        if (isPresent(user.getName()))                present.add("NAME");
        if (isPresent(user.getEmail()))               present.add("EMAIL");
        if (isPresent(user.getPassword()))            present.add("PASSWORD");
        if (user.getProfileType() != null)            present.add("PROFILE_TYPE");

        // Set difference: requiredTypes - present = missing
        Set<String> missing = new LinkedHashSet<>(requiredTypes);
        missing.removeAll(present);

        return new ValidationResult(
                List.copyOf(present),
                List.copyOf(missing),
                missing.isEmpty()
        );
    }

    /**
     * @return the set of required record types loaded from configuration
     */
    public Set<String> getRequiredTypes() {
        return requiredTypes;
    }

    private boolean isPresent(String value) {
        return value != null && !value.isBlank();
    }
}
