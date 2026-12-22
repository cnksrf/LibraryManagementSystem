package com.library.database;

import com.library.model.Reader;
import com.library.model.User;
import com.library.repository.UserRepository;
import com.library.service.AuthenticationService;
import com.library.util.PasswordUtil;

import java.io.Console;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;

// Manual integration check only. The owner connection stays in the test sources.
public final class LoginCheck {
    private static final String INSERT_READER = """
            INSERT INTO LIBRARY_OWNER.USERS
                (user_id, first_name, last_name, email, password_hash, role, account_status)
            VALUES (?, 'Test', 'Reader', ?, ?, 'Reader', 'ACTIVE')
            """;
    private static final String DISABLE_READER = """
            UPDATE LIBRARY_OWNER.USERS SET account_status = 'INACTIVE'
            WHERE user_id = ? AND email = ?
            """;
    private static final String COUNT_READER = """
            SELECT COUNT(*) FROM LIBRARY_OWNER.USERS WHERE user_id = ? OR email = ?
            """;

    private LoginCheck() {
    }

    public static void main(String[] args) throws SQLException, ClassNotFoundException {
        Class.forName("oracle.jdbc.OracleDriver");
        UUID token = UUID.randomUUID();
        String email = "test-" + token + "@example.invalid";
        String password = UUID.randomUUID().toString();
        // A temporary negative ID avoids consuming SEQ_USERS.
        int id = -1 - (token.hashCode() & 0x3fffffff);

        try (Connection app = connect("LIBRARY_APP")) {
            AuthenticationService auth = new AuthenticationService(new UserRepository(app));
            check(auth.login(email, password).isEmpty(), "Unknown account accepted");
            System.out.println("APP LOOKUP OK");
        }

        // Oracle isolates uncommitted changes. Test the temporary reader on
        // the connection that inserted it, using the same login procedure.
        try (Connection owner = connect("LIBRARY_OWNER")) {
            owner.setAutoCommit(false);
            try {
                check(isAbsent(owner, id, email), "Temporary ID already exists");
                try (PreparedStatement insert = owner.prepareStatement(INSERT_READER)) {
                    insert.setInt(1, id);
                    insert.setString(2, email);
                    insert.setString(3, PasswordUtil.hashPassword(password));
                    check(insert.executeUpdate() == 1, "Could not create temporary reader");
                }

                AuthenticationService auth = new AuthenticationService(new UserRepository(owner));
                User user = auth.login(" " + email.toUpperCase(Locale.ROOT) + " ", password)
                        .orElseThrow(() -> new SQLException("Expected a valid reader"));
                check(user instanceof Reader && user.getId() == id && email.equals(user.getEmail())
                        && "Test Reader".equals(user.getName()), "Reader mapping failed");
                System.out.println("READER LOGIN OK");

                check(auth.login(email, password + "x").isEmpty(), "Incorrect password accepted");
                System.out.println("WRONG PASSWORD REJECTED");

                try (PreparedStatement disable = owner.prepareStatement(DISABLE_READER)) {
                    disable.setInt(1, id);
                    disable.setString(2, email);
                    check(disable.executeUpdate() == 1, "Could not disable temporary reader");
                }
                check(auth.login(email, password).isEmpty(), "Inactive account accepted");
                System.out.println("INACTIVE ACCOUNT REJECTED");
            } finally {
                owner.rollback();
            }
            check(isAbsent(owner, id, email), "Temporary reader still present");
            System.out.println("ROLLBACK OK");
        }
        System.out.println("LOGIN CHECK OK");
    }

    private static boolean isAbsent(Connection connection, int id, String email) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(COUNT_READER)) {
            query.setInt(1, id);
            query.setString(2, email);
            try (ResultSet rows = query.executeQuery()) {
                return rows.next() && rows.getInt(1) == 0;
            }
        }
    }

    private static Connection connect(String user) throws SQLException {
        Console console = System.console();
        if (console == null) {
            throw new IllegalStateException("Start LoginCheck in an interactive terminal.");
        }
        char[] password = console.readPassword("%s password: ", user);
        if (password == null || password.length == 0) {
            throw new IllegalArgumentException("Database password required.");
        }
        try {
            return DatabaseConnection.getConnection(user, new String(password));
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private static void check(boolean passed, String message) throws SQLException {
        if (!passed) {
            throw new SQLException(message);
        }
    }
}
