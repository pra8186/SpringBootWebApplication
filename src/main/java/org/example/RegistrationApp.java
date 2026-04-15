package org.example;

import org.example.model.ProfileType;
import org.example.model.User;
import org.example.model.UserFactory;
import org.example.repository.UserRepository;
import org.example.service.UserService;
import org.example.service.UserValidationService;
import org.example.service.ValidationResult;
import org.example.util.TableFormatter;
import org.example.util.TableFormatter.Column;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Profile;

import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Scanner;
import java.util.regex.Pattern;

/**
 * Interactive console for managing users.
 *
 * <p>Run via: {@code ./gradlew runConsole}
 * <p>Gated by {@code @Profile("console")} so it does not activate
 * when other runners (e.g. demo) start the Spring context.
 */
@SpringBootApplication
@Profile("console")
public class RegistrationApp implements CommandLineRunner {

    public static void main(String[] args) {
        SpringApplication.run(RegistrationApp.class, args);
    }

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^.+@[a-zA-Z0-9.-]+\\.(com|in)$");

    private static final List<Column<User>> USER_COLUMNS = List.of(
            new Column<>("ID", 36, User::getId),
            new Column<>("NAME", 20, User::getName),
            new Column<>("EMAIL", 30, User::getEmail),
            new Column<>("PROFILE TYPE", 14, User::getProfileType)
    );

    private static final List<Column<User>> USER_COLUMNS_WITH_DATE = List.of(
            new Column<>("ID", 36, User::getId),
            new Column<>("NAME", 20, User::getName),
            new Column<>("EMAIL", 30, User::getEmail),
            new Column<>("PROFILE TYPE", 14, User::getProfileType),
            new Column<>("CREATED AT", 19, User::getCreatedAt)
    );

    private final UserRepository repo;
    private final UserService service;
    private final UserValidationService validationService;

    /**
     * Constructor injection — Spring supplies all beans.
     *
     * @param repo              the user data-access object
     * @param service           the user service layer
     * @param validationService the user profile validation service
     */
    public RegistrationApp(UserRepository repo, UserService service,
                           UserValidationService validationService) {
        this.repo = repo;
        this.service = service;
        this.validationService = validationService;
    }

    /**
     * Called by Spring after the context is ready. Starts the interactive menu loop.
     *
     * @param args command-line arguments (unused)
     */
    @Override
    public void run(String... args) {
        try (Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8)) {
            runLoop(scanner);
        } catch (Exception e) {
            System.err.println(e.getMessage());
        }
        finally {
            System.exit(0);
        }
    }

    private void runLoop(Scanner scanner) throws SQLException {
        boolean running = true;
        while (running) {
            printMenu();
            String choice = scanner.nextLine().trim();
            try {
                running = handleChoice(choice, scanner);
            } catch (IllegalArgumentException ex) {
                System.out.println("Invalid input: " + ex.getMessage());
            } catch (SQLException ex) {
                printSqlException(ex);
            }
        }
    }

    private void printMenu() {
        System.out.println();
        System.out.println("--- User Console ---");
        System.out.println("1  Register user");
        System.out.println("2  Find user by ID");
        System.out.println("3  Find users by name");
        System.out.println("4  Update user email");
        System.out.println("5  List all users (sorted)");
        System.out.println("6  Search users by name (ILIKE)");
        System.out.println("7  Validate user profile");
        System.out.println("0  Exit");
        System.out.print("Choice: ");
    }

    private boolean handleChoice(String choice, Scanner scanner) throws SQLException {
        return switch (choice) {
            case "1" -> { registerUser(scanner); yield true; }
            case "2" -> { findById(scanner); yield true; }
            case "3" -> { findByName(scanner); yield true; }
            case "4" -> { updateEmail(scanner); yield true; }
            case "5" -> { listUsersSorted(scanner); yield true; }
            case "6" -> { searchUsers(scanner); yield true; }
            case "7" -> { validateUser(scanner); yield true; }
            case "0" -> { System.out.println("Goodbye."); yield false; }
            default  -> { System.out.println("Unknown option."); yield true; }
        };
    }

    private void registerUser(Scanner scanner) throws SQLException {
        System.out.print("Name: ");
        String name = scanner.nextLine().trim();
        String email = readValidEmail(scanner);
        String password = readValidPassword(scanner);
        ProfileType profileType = readProfileType(scanner);

        User user = UserFactory.createUser(name, email, profileType, password);
        boolean created = repo.insertUser(user);
        System.out.println(created ? user : "User was not created.");
    }

    private void findById(Scanner scanner) throws SQLException {
        System.out.print("User ID: ");
        String id = scanner.nextLine().trim();
        Optional<User> result = repo.findById(id);
        if (result.isPresent()) {
            TableFormatter.print(List.of(result.get()), USER_COLUMNS);
        } else {
            System.out.println("No user found with ID: " + id);
        }
    }

    private void findByName(Scanner scanner) throws SQLException {
        System.out.print("Name: ");
        String name = scanner.nextLine().trim();
        List<User> users = repo.findAllByName(name);
        if (users.isEmpty()) {
            System.out.println("No users found with name: " + name);
            return;
        }
        TableFormatter.print(users, USER_COLUMNS);
    }

    private void updateEmail(Scanner scanner) throws SQLException {
        System.out.print("User ID: ");
        String id = scanner.nextLine().trim();
        String newEmail = readValidEmail(scanner);
        boolean updated = repo.updateEmail(id, newEmail);
        System.out.println(updated ? "Email updated." : "No row updated (check user ID).");
    }

    private void listUsersSorted(Scanner scanner) throws SQLException {
        System.out.println("Sort by:");
        System.out.println("  1 / Date created (newest first)");
        System.out.println("  2 / Name (A-Z)");
        System.out.print("Choice: ");
        String sortChoice = scanner.nextLine().trim();

        List<User> users = switch (sortChoice) {
            case "1" -> service.getAllUsersSortedByDateDesc();
            case "2" -> service.getAllUsersSortedByName();
            default -> {
                System.out.println("Invalid sort option, using default (date descending).");
                yield service.getAllUsersSortedByDateDesc();
            }
        };
        TableFormatter.print(users, USER_COLUMNS_WITH_DATE);
    }

    private void searchUsers(Scanner scanner) throws SQLException {
        System.out.print("Your User ID: ");
        String userId = scanner.nextLine().trim();
        System.out.print("Search term: ");
        String term = scanner.nextLine().trim();
        List<User> results = repo.searchByName(userId, term);
        if (results.isEmpty()) {
            System.out.println("No users found matching '" + term + "'.");
            return;
        }
        TableFormatter.print(results, USER_COLUMNS);
    }

    private void validateUser(Scanner scanner) throws SQLException {
        System.out.print("User ID to validate: ");
        String id = scanner.nextLine().trim();
        try {
            ValidationResult result = validationService.validate(id);
            java.util.Set<String> presentSet = new java.util.HashSet<>(result.getPresentTypes());

            List<String> allTypes = new java.util.ArrayList<>(validationService.getRequiredTypes());
            List<Column<String>> cols = List.of(
                    new Column<>("STATUS", 8, t -> presentSet.contains(t) ? "\u2611" : "\u2610"),
                    new Column<>("RECORD TYPE", 20, t -> t)
            );
            TableFormatter.print(allTypes, cols);
            System.out.println("Profile complete: " + result.isComplete());
        } catch (NoSuchElementException ex) {
            System.out.println(ex.getMessage());
        }
    }

    private static void printSqlException(SQLException ex) {
        String state = ex.getSQLState();
        if ("23505".equals(state)) {
            System.out.println("Constraint: duplicate value (unique key).");
        } else if ("23503".equals(state)) {
            System.out.println("Constraint: referenced row missing (foreign key).");
        } else if ("23514".equals(state)) {
            System.out.println("Constraint: check violation.");
        } else {
            System.out.println("Database error: " + ex.getMessage());
        }
    }

    private static String readValidEmail(Scanner scanner) {
        while (true) {
            System.out.print("Email: ");
            String email = scanner.nextLine().trim();
            if (EMAIL_PATTERN.matcher(email).matches()) {
                return email;
            }
            System.out.println("Invalid email. Use a valid address (e.g. name@example.com).");
        }
    }

    private static String readValidPassword(Scanner scanner) {
        while (true) {
            System.out.print("Password: ");
            String password = scanner.nextLine();
            if (password.length() >= 8) {
                return password;
            }
            System.out.println("Password must be at least 8 characters.");
        }
    }

    private static ProfileType readProfileType(Scanner scanner) {
        while (true) {
            System.out.println("Profile type — enter 1, 2, 3 or name:");
            System.out.println("  1 / INDIVIDUAL");
            System.out.println("  2 / TAX_PREPARER");
            System.out.println("  3 / ADMIN");
            System.out.print("Choice: ");
            String line = scanner.nextLine().trim();
            try {
                return ProfileType.parseConsoleChoice(line);
            } catch (IllegalArgumentException ex) {
                System.out.println(ex.getMessage());
            }
        }
    }
}
