package org.example;

import org.example.repository.UserRepository;
import org.example.service.UserService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;
import java.util.Set;

/**
 * Explicit bean definitions for the application.
 *
 * <p>All wiring is done here via {@code @Bean} factory methods
 * with constructor injection.
 */
@Configuration
public class AppConfig {

    /**
     * Creates the {@link UserRepository} bean, injecting the Spring-managed
     * HikariCP {@link DataSource}.
     *
     * @param dataSource auto-configured by Spring Boot from
     *                   {@code spring.datasource.*} properties
     * @return repository instance
     */
    @Bean
    public UserRepository userRepository(DataSource dataSource) {
        return new UserRepository(dataSource);
    }

    /**
     * Creates the {@link UserService} bean, injecting the repository.
     *
     * @param userRepository the DAO bean defined above
     * @return service instance
     */
    @Bean
    public UserService userService(UserRepository userRepository) {
        return new UserService(userRepository);
    }

    /**
     * Loads the required record types from {@code app.validation.required-types}
     * in {@code application.properties}.
     *
     * <p>Spring's {@code @Value} with {@code #{'..'.split(',')}} natively
     * splits the CSV into a {@code Set<String>} — no manual parsing needed.
     * Changing the property value changes the validation rules without
     * modifying any code.
     *
     * @param requiredTypes auto-split from CSV by SpEL
     * @return set of required type names
     */
    @Bean
    public Set<String> requiredTypes(
            @Value("#{'${app.validation.required-types}'.split(',')}") Set<String> requiredTypes) {
        return requiredTypes;
    }
}
