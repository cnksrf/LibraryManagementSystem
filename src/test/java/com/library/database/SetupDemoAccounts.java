package com.library.database;

import com.library.model.Administrator;
import com.library.model.DemoAccount;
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
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static com.library.model.DemoAccount.*;

// Local demo data only. This class is not packaged with the JavaFX client.
public final class SetupDemoAccounts {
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

    private static final String MEMBERSHIP = """
            INSERT INTO LIBRARY_OWNER.LIB_MEMBERS
                (reader_id, approved_at, changed_by, subscribed)
            VALUES (?, LOCALTIMESTAMP, ?, 1)
            """;

    private SetupDemoAccounts() {}

    public static void main(String[] args) throws SQLException, ClassNotFoundException {
        boolean fresh = args.length == 1 && "--fresh".equals(args[0]);
        if (args.length != 0 && !fresh) throw new IllegalArgumentException("Use no arguments or --fresh.");
        Class.forName("oracle.jdbc.OracleDriver");
        Console console = System.console();
        if (console == null) {
            throw new IllegalStateException("Start SetupDemoAccounts in an interactive terminal.");
        }
        Map<DemoAccount, char[]> secrets = new EnumMap<>(DemoAccount.class);
        try {
            try (Connection connection = openLocalDatabase(console)) {
                prepare(connection, console, fresh, secrets);
            }
            if (fresh) {
                // The owner connection is closed. Check logins over the real application connections.
                OracleRoleCheck.checkFresh(console, secrets);
            }
        } catch (java.util.concurrent.CancellationException cancelled) {
            throw new IllegalStateException("CANCELLED - NO CHANGES to demo accounts.", cancelled);
        } finally {
            for (char[] secret : secrets.values()) Arrays.fill(secret, '\0');
        }
    }

    private static void prepare(Connection connection, Console console, boolean fresh,
                                Map<DemoAccount, char[]> secrets) throws SQLException {
        List<DemoAccount> missing = new ArrayList<>();
        for (DemoAccount account : DemoAccount.values()) {
            if (exists(connection, account)) {
                if (fresh) throw new SQLException("Existing demo account. Use check. No changes made.");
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
        for (DemoAccount account : DemoAccount.values()) {
            if (missing.contains(account)) {
                secrets.put(account, newPassword(console, account, secrets));
            } else if (account == ADMIN && missing.contains(OPERATOR)) {
                secrets.put(ADMIN, read(console, "Current admin@example.com password: "));
            }
        }
        install(connection, missing, secrets, fresh);
        for (DemoAccount account : missing) {
            console.printf("CREATED    %s (%s)%n", account.email(), account.role());
        }
        console.printf("DEMO ACCOUNTS READY%n");
    }

    private static boolean exists(Connection connection, DemoAccount account) throws SQLException {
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

    private static void install(Connection connection, List<DemoAccount> missing,
                                Map<DemoAccount, char[]> secrets, boolean fresh) throws SQLException {
        Map<DemoAccount, User> created = new EnumMap<>(DemoAccount.class);
        AuthenticationService auth = new AuthenticationService(new UserRepository(connection));
        connection.setAutoCommit(false);
        try {
            for (DemoAccount account : missing) {
                if (account == OPERATOR) {
                    User admin = verify(auth, ADMIN, secrets.get(ADMIN));
                    if (!(admin instanceof Administrator)) {
                        throw new SQLException("Administrator approval required.");
                    }
                }
                String hash = PasswordUtil.hashPassword(new String(secrets.get(account)));
                try (PreparedStatement insert = connection.prepareStatement(INSERT)) {
                    insert.setString(1, account.displayName());
                    insert.setString(2, account.email());
                    insert.setString(3, hash);
                    insert.setString(4, account.role());
                    insert.setString(5, account.email());
                    if (insert.executeUpdate() != 1) {
                        throw new SQLException("Account changed during setup. Run the check again.");
                    }
                }
                created.put(account, verify(auth, account, secrets.get(account)));
            }
            if (fresh) {
                // Both IDs belong to new, verified users in this transaction. Never resume a paused account.
                insertMembership(connection, (Reader) created.get(READER), (Operator) created.get(OPERATOR));
            }
            connection.commit();
        } catch (SQLException | RuntimeException error) {
            connection.rollback();
            throw error;
        }
    }

    static void insertMembership(Connection db, Reader reader, Operator operator) throws SQLException {
        try (PreparedStatement membership = db.prepareStatement(MEMBERSHIP)) {
            membership.setInt(1, reader.getId());
            membership.setInt(2, operator.getId());
            if (membership.executeUpdate() != 1) throw new SQLException("Demo subscription failed.");
        }
    }

    private static User verify(AuthenticationService auth, DemoAccount account, char[] password)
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

    private static char[] newPassword(Console console, DemoAccount account, Map<DemoAccount, char[]> used) {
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
