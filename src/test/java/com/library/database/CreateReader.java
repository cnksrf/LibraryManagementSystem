package com.library.database;

import com.library.model.Reader;
import com.library.model.User;
import com.library.repository.UserRepository;
import com.library.service.AuthenticationService;
import com.library.util.PasswordUtil;

import java.io.Console;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Locale;

// Local setup utility. This code is outside the packaged JavaFX application.
public final class CreateReader {
    private static final String INSERT = """
            INSERT INTO LIBRARY_OWNER.USERS
                (user_id, first_name, last_name, email, password_hash, role, account_status)
            SELECT LIBRARY_OWNER.SEQ_USERS.NEXTVAL, ?, ?, ?, ?, 'Reader', 'ACTIVE'
            FROM dual
            WHERE NOT EXISTS (
                SELECT 1 FROM LIBRARY_OWNER.USERS WHERE LOWER(TRIM(email)) = LOWER(?)
            )
            """;

    private CreateReader() {
    }

    public static void main(String[] args) throws SQLException, ClassNotFoundException {
        Class.forName("oracle.jdbc.OracleDriver");
        Console console = System.console();
        if (console == null) {
            throw new IllegalStateException("Start CreateReader in an interactive terminal.");
        }
        try (Connection owner = openOwnerConnection(console)) {
            String first = readText(console, "First name", 100);
            String last = readText(console, "Last name", 100);
            String email = readText(console, "Reader email", 150).toLowerCase(Locale.ROOT);
            if (!email.matches("[a-z0-9._%+-]+@[a-z0-9.-]+[.][a-z]{2,}")) {
                throw new IllegalArgumentException("Enter a standard email address.");
            }
            String password = newPassword(console);
            if (password == null) {
                console.printf("CANCELLED - NO CHANGES%n");
                return;
            }
            String hash = PasswordUtil.hashPassword(password);
            owner.setAutoCommit(false);
            try {
                int inserted;
                try (PreparedStatement statement = owner.prepareStatement(INSERT)) {
                    statement.setString(1, first);
                    statement.setString(2, last);
                    statement.setString(3, email);
                    statement.setString(4, hash);
                    statement.setString(5, email);
                    inserted = statement.executeUpdate();
                }
                if (inserted == 0) {
                    owner.rollback();
                    System.out.println("EMAIL ALREADY EXISTS - NO CHANGES");
                    return;
                }
                if (inserted != 1) {
                    throw new SQLException("Unexpected row count when creating reader.");
                }
                AuthenticationService auth = new AuthenticationService(new UserRepository(owner));
                User user = auth.login(email, password)
                        .orElseThrow(() -> new SQLException("Reader verification failed."));
                if (!(user instanceof Reader) || !email.equals(user.getEmail())) {
                    throw new SQLException("Unexpected account returned.");
                }
                owner.commit();
                System.out.println("READER CREATED");
            } catch (SQLException | RuntimeException error) {
                owner.rollback();
                throw error;
            }
        }
    }

    private static String readText(Console console, String label, int limit) {
        String value = console.readLine("%s: ", label);
        if (value == null || value.isBlank() || value.strip().length() > limit) {
            throw new IllegalArgumentException(label + " is required (max " + limit + ").");
        }
        return value.strip();
    }

    private static Connection openOwnerConnection(Console console) throws SQLException {
        char[] secret = console.readPassword("LIBRARY_OWNER password: ");
        if (secret == null || secret.length == 0) {
            throw new IllegalArgumentException("Database password required.");
        }
        try {
            return DatabaseConnection.getConnection("LIBRARY_OWNER", new String(secret));
        } finally {
            Arrays.fill(secret, '\0');
        }
    }

    private static String newPassword(Console console) {
        while (true) {
            char[] first = console.readPassword("New reader password (15-128 characters): ");
            if (first == null) {
                return null;
            }
            char[] repeat = null;
            try {
                int length = Character.codePointCount(first, 0, first.length);
                if (length < 15 || length > 128) {
                    console.printf("Received %d characters. Enter 15 to 128 and try again.%n", length);
                    continue;
                }
                if (java.nio.CharBuffer.wrap(first).codePoints().allMatch(Character::isWhitespace)) {
                    console.printf("A password cannot contain only spaces. Try again.%n");
                    continue;
                }
                repeat = console.readPassword("Repeat reader password: ");
                if (repeat == null) {
                    return null;
                }
                if (!Arrays.equals(first, repeat)) {
                    console.printf("Passwords do not match. Enter both again.%n");
                    continue;
                }
                return new String(first);
            } finally {
                Arrays.fill(first, '\0');
                if (repeat != null) {
                    Arrays.fill(repeat, '\0');
                }
            }
        }
    }
}
