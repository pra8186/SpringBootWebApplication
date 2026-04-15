package org.example.repository;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.example.model.ProfileType;
import org.example.model.User;
import org.junit.jupiter.api.*;

import javax.sql.DataSource;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for {@link UserRepository} against H2 in-memory database
 * in PostgreSQL compatibility mode.
 */
class UserRepositoryTest {

    private static HikariDataSource dataSource;
    private static UserRepository repo;

    @BeforeAll
    static void initPool() throws Exception {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1;MODE=PostgreSQL");
        config.setUsername("sa");
        config.setPassword("");
        config.setMaximumPoolSize(3);
        dataSource = new HikariDataSource(config);

        // Run schema
        try (InputStream is = UserRepositoryTest.class.getClassLoader()
                .getResourceAsStream("h2-schema.sql")) {
            assertNotNull(is, "h2-schema.sql not found");
            String sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            try (Connection conn = dataSource.getConnection();
                 Statement stmt = conn.createStatement()) {
                stmt.execute(sql);
            }
        }
        repo = new UserRepository(dataSource);
    }

    @AfterAll
    static void tearDown() {
        if (dataSource != null) dataSource.close();
    }

    @BeforeEach
    void clearTable() throws SQLException {
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("DELETE FROM userinfo.users");
        }
    }

    private User newUser(String name, String email, ProfileType type) {
        return new User(UUID.randomUUID().toString(), name, email, type,
                "hashed_pw", LocalDateTime.now());
    }

    // --- insertUser ---

    @Test
    void insertUser_returnsTrue() throws SQLException {
        assertTrue(repo.insertUser(newUser("Alice", "alice@example.com", ProfileType.INDIVIDUAL)));
    }

    @Test
    void insertUser_duplicateEmail_throws() throws SQLException {
        repo.insertUser(newUser("A", "dup@example.com", ProfileType.ADMIN));
        assertThrows(SQLException.class,
                () -> repo.insertUser(newUser("B", "dup@example.com", ProfileType.ADMIN)));
    }

    // --- findById ---

    @Test
    void findById_existing_returnsUser() throws SQLException {
        User user = newUser("Bob", "bob@example.com", ProfileType.TAX_PREPARER);
        repo.insertUser(user);

        Optional<User> found = repo.findById(user.getId());
        assertTrue(found.isPresent());
        assertEquals("Bob", found.get().getName());
        assertEquals("bob@example.com", found.get().getEmail());
    }

    @Test
    void findById_nonExisting_returnsEmpty() throws SQLException {
        assertTrue(repo.findById("no-such-id").isEmpty());
    }

    // --- findAllByName ---

    @Test
    void findAllByName_matchesExact() throws SQLException {
        repo.insertUser(newUser("Carol", "c1@example.com", ProfileType.INDIVIDUAL));
        repo.insertUser(newUser("Carol", "c2@example.com", ProfileType.ADMIN));
        repo.insertUser(newUser("Dave", "d@example.com", ProfileType.INDIVIDUAL));

        List<User> results = repo.findAllByName("Carol");
        assertEquals(2, results.size());
        assertTrue(results.stream().allMatch(u -> "Carol".equals(u.getName())));
    }

    @Test
    void findAllByName_noMatch_returnsEmpty() throws SQLException {
        repo.insertUser(newUser("Eve", "e@example.com", ProfileType.ADMIN));
        assertTrue(repo.findAllByName("Nobody").isEmpty());
    }

    // --- findAll ---

    @Test
    void findAll_emptyTable() throws SQLException {
        assertTrue(repo.findAll().isEmpty());
    }

    @Test
    void findAll_returnsAll() throws SQLException {
        repo.insertUser(newUser("F", "f@example.com", ProfileType.INDIVIDUAL));
        repo.insertUser(newUser("G", "g@example.com", ProfileType.ADMIN));
        assertEquals(2, repo.findAll().size());
    }

    // --- updateEmail ---

    @Test
    void updateEmail_existing_returnsTrue() throws SQLException {
        User user = newUser("Hank", "hank@example.com", ProfileType.INDIVIDUAL);
        repo.insertUser(user);

        assertTrue(repo.updateEmail(user.getId(), "hank.new@example.com"));
        assertEquals("hank.new@example.com", repo.findById(user.getId()).get().getEmail());
    }

    @Test
    void updateEmail_nonExisting_returnsFalse() throws SQLException {
        assertFalse(repo.updateEmail("no-id", "x@example.com"));
    }

    // --- searchByName ---

    @Test
    void searchByName_singleTerm_partialMatch() throws SQLException {
        User alice = newUser("Alice Smith", "as@example.com", ProfileType.INDIVIDUAL);
        User bob = newUser("Bob", "b@example.com", ProfileType.ADMIN);
        User searcher = newUser("Searcher", "s@example.com", ProfileType.INDIVIDUAL);
        repo.insertUser(alice);
        repo.insertUser(bob);
        repo.insertUser(searcher);

        List<User> results = repo.searchByName(searcher.getId(), "alice");
        assertEquals(1, results.size());
        assertEquals("Alice Smith", results.get(0).getName());
    }

    @Test
    void searchByName_multiWord_andLogic() throws SQLException {
        repo.insertUser(newUser("Alice Smith", "as@example.com", ProfileType.INDIVIDUAL));
        repo.insertUser(newUser("Alice Johnson", "aj@example.com", ProfileType.ADMIN));
        User searcher = newUser("Searcher", "s@example.com", ProfileType.INDIVIDUAL);
        repo.insertUser(searcher);

        List<User> results = repo.searchByName(searcher.getId(), "alice smith");
        assertEquals(1, results.size());
        assertEquals("Alice Smith", results.get(0).getName());
    }

    @Test
    void searchByName_excludesSelf() throws SQLException {
        User self = newUser("Alice", "a@example.com", ProfileType.INDIVIDUAL);
        repo.insertUser(self);

        assertTrue(repo.searchByName(self.getId(), "Alice").isEmpty());
    }

    @Test
    void searchByName_noMatch_returnsEmpty() throws SQLException {
        repo.insertUser(newUser("Zara", "z@example.com", ProfileType.ADMIN));
        assertTrue(repo.searchByName("other", "zzzzz").isEmpty());
    }
}
