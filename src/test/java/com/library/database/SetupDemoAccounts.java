package com.library.database;

import com.library.model.Administrator;
import com.library.model.Operator;
import com.library.model.Reader;
import com.library.model.User;
import com.library.repository.UserRepository;
import com.library.service.AuthenticationService;
import com.library.util.PasswordUtil;

import java.io.Console;
import java.nio.CharBuffer;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Local demo data only. This class is not packaged with the JavaFX client.
public final class SetupDemoAccounts {
    private record Account(String email, String name, String role, Class<? extends User> type) {}

    private static final Account ADMIN = new Account(
            "admin@example.com", "Admin", "Administrator", Administrator.class);
    private static final Account OPERATOR = new Account(
            "operator@example.com", "Operator", "Operator", Operator.class);
    private static final Account READER = new Account(
            "reader@example.com", "Reader", "Reader", Reader.class);
    private static final List<Account> ACCOUNTS = List.of(ADMIN, OPERATOR, READER);

    private static final String FIND = """
            SELECT role, account_status
            FROM LIBRARY_OWNER.USERS
            WHERE LOWER(TRIM(email)) = ?
            """;
    private static final String INSERT = """
            INSERT INTO LIBRARY_OWNER.USERS
                (user_id, first_name, last_name, email, password_hash, role, account_status)
            SELECT LIBRARY_OWNER.SEQ_USERS.NEXTVAL, 'Demo', ?, ?, ?, ?, 'ACTIVE'
            FROM dual
            WHERE NOT EXISTS (
                SELECT 1 FROM LIBRARY_OWNER.USERS WHERE LOWER(TRIM(email)) = ?
            )
            """;

    private SetupDemoAccounts() {}

    public static void main(String[] args) throws SQLException, ClassNotFoundException {
        Class.forName("oracle.jdbc.OracleDriver");
        Console console = System.console();
        if (console == null) {
            throw new IllegalStateException("Start SetupDemoAccounts in an interactive terminal.");
        }
        try (Connection connection = openLocalDatabase(console)) {
            List<Account> missing = new ArrayList<>();
            for (Account account : ACCOUNTS) {
                if (exists(connection, account)) {
                    console.printf("UNCHANGED  %s%n", account.email());
                } else {
                    missing.add(account);
                }
            }
            if (missing.isEmpty()) {
                console.printf("DEMO ACCOUNTS READY - NO CHANGES%n");
                return;
            }

            // Finish all prompts before opening the write transaction.
            Map<Account, char[]> secrets = new LinkedHashMap<>();
            try {
                for (Account account : ACCOUNTS) {
                    if (missing.contains(account)) {
                        secrets.put(account, newPassword(console, account, secrets));
                    } else if (account == ADMIN && missing.contains(OPERATOR)) {
                        secrets.put(ADMIN, read(console, "Current admin@example.com password: "));
                    }
                }
                install(connection, missing, secrets);
            } catch (java.util.concurrent.CancellationException cancelled) {
                console.printf("CANCELLED - NO CHANGES%n");
                return;
            } finally {
                for (char[] secret : secrets.values()) {
                    Arrays.fill(secret, '\0');
                }
            }
            for (Account account : missing) {
                console.printf("CREATED    %s (%s)%n", account.email(), account.role());
            }
            console.printf("DEMO ACCOUNTS READY%n");
        }
    }

    private static boolean exists(Connection connection, Account account) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(FIND)) {
            query.setString(1, account.email());
            try (ResultSet rows = query.executeQuery()) {
                if (!rows.next()) return false;
                boolean valid = account.role().equalsIgnoreCase(rows.getString(1))
                        && "ACTIVE".equals(rows.getString(2));
                if (!valid || rows.next()) {
                    throw new SQLException("Account conflict for " + account.email()
                            + ". Check the role, status and duplicate emails. No changes made.");
                }
                return true;
            }
        }
    }

    private static void install(Connection connection, List<Account> missing,
                                Map<Account, char[]> secrets) throws SQLException {
        AuthenticationService auth = new AuthenticationService(new UserRepository(connection));
        connection.setAutoCommit(false);
        try {
            for (Account account : missing) {
                if (account == OPERATOR) {
                    User admin = verify(auth, ADMIN, secrets.get(ADMIN));
                    if (!(admin instanceof Administrator)) {
                        throw new SQLException("Administrator approval required.");
                    }
                }
                String hash = PasswordUtil.hashPassword(new String(secrets.get(account)));
                try (PreparedStatement insert = connection.prepareStatement(INSERT)) {
                    insert.setString(1, account.name());
                    insert.setString(2, account.email());
                    insert.setString(3, hash);
                    insert.setString(4, account.role());
                    insert.setString(5, account.email());
                    if (insert.executeUpdate() != 1) {
                        throw new SQLException("Account changed during setup. Run the check again.");
                    }
                }
                verify(auth, account, secrets.get(account));
            }
            connection.commit();
        } catch (SQLException | RuntimeException error) {
            connection.rollback();
            throw error;
        }
    }

    private static User verify(AuthenticationService auth, Account account, char[] password)
            throws SQLException {
        return auth.login(account.email(), new String(password))
                .filter(account.type()::isInstance)
                .filter(user -> account.email().equalsIgnoreCase(user.getEmail()))
                .orElseThrow(() -> new SQLException("Login check failed for " + account.email()));
    }

    private static Connection openLocalDatabase(Console console) throws SQLException {
        char[] owner = console.readPassword("LIBRARY_OWNER password: ");
        if (owner == null || owner.length == 0) {
            throw new IllegalArgumentException("Database password required.");
        }
        try {
            return DatabaseConnection.getConnection("LIBRARY_OWNER", new String(owner));
        } finally {
            Arrays.fill(owner, '\0');
        }
    }

    private static char[] read(Console console, String prompt) {
        char[] value = console.readPassword("%s", prompt);
        if (value == null) throw new java.util.concurrent.CancellationException();
        return value;
    }

    private static char[] newPassword(Console console, Account account, Map<Account, char[]> used) {
        while (true) {
            char[] value = read(console, "New password for " + account.email() + " (15-128): ");
            try {
                int length = Character.codePointCount(value, 0, value.length);
                if (length < 15 || length > 128 || CharBuffer.wrap(value).codePoints().allMatch(Character::isWhitespace)) {
                    console.printf("Use a non-blank password with 15 to 128 characters.%n");
                    continue;
                }
                if (used.values().stream().anyMatch(other -> Arrays.equals(other, value))) {
                    console.printf("Use a separate password for each account.%n");
                    continue;
                }
                char[] repeat = read(console, "Repeat password: ");
                try {
                    if (Arrays.equals(value, repeat)) {
                        return value.clone();
                    }
                    console.printf("Passwords do not match. Try again.%n");
                } finally {
                    Arrays.fill(repeat, '\0');
                }
            } finally {
                Arrays.fill(value, '\0');
            }
        }
    }
}
