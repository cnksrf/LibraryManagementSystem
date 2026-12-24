package com.library.database;

import com.library.command.CommandProcessor;
import com.library.command.ShowBooksCommand;
import com.library.command.ShowBorrowRecordsCommand;
import com.library.command.ShowReportsCommand;
import com.library.command.ShowUsersCommand;
import com.library.command.SignInCommand;
import com.library.model.BookCatalog;
import com.library.model.DemoAccount;
import com.library.model.Desk.Page;
import com.library.model.Desk.Row;
import com.library.model.User;
import com.library.repository.BookRepository;
import com.library.repository.DeskRepository;
import com.library.repository.UserRepository;
import com.library.service.AuthenticationService;
import com.library.service.BookService;
import com.library.service.DeskService;

import java.io.Console;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

// Manual integration check for the local XE demo accounts. No writes or password arguments.
public final class OracleRoleCheck {
    private final Console console;
    private final CommandProcessor commands = new CommandProcessor();
    private final Map<DemoAccount, char[]> demoPasswords;

    private OracleRoleCheck(Console console, Map<DemoAccount, char[]> demoPasswords) {
        this.console = console;
        this.demoPasswords = demoPasswords;
    }

    public static void main(String[] args) throws SQLException, ClassNotFoundException {
        if (System.console() == null || args.length != 0) {
            throw new IllegalStateException("Use an interactive terminal without arguments.");
        }
        Class.forName("oracle.jdbc.OracleDriver");
        new OracleRoleCheck(System.console(), Map.of()).run();
    }

    static void checkFresh(Console console, Map<DemoAccount, char[]> passwords) throws SQLException {
        if (passwords.size() != DemoAccount.values().length) {
            throw new IllegalArgumentException("All three demo logins are required.");
        }
        new OracleRoleCheck(console, passwords).run();
    }

    private void run() throws SQLException {
        try (Connection app = connect("LIBRARY_APP")) {
            AuthenticationService auth = new AuthenticationService(new UserRepository(app));
            BookRepository books = new BookRepository(app);
            User reader = login(auth, DemoAccount.READER);
            var catalog = commands.execute(new ShowBooksCommand(new BookService(), books)).getCatalog();
            if (!demoPasswords.isEmpty()) verifySeed(catalog);
            require(!catalog.books().isEmpty(), "Empty catalog. Check the installed data.");
            DeskService personal = new DeskService(new DeskRepository(app));
            var loans = commands.execute(new ShowBorrowRecordsCommand(personal, reader, Page.MY_LOANS)).getLoans();
            require(loans.stream().allMatch(row -> row.readerId() == reader.getId()),
                    "MY_LOANS returned a record for another reader.");
            console.printf("READER OK - %d titles, %d copies, %d personal loans%n",
                    catalog.books().size(), catalog.totalCopies(), loans.size());

            User operator = login(auth, DemoAccount.OPERATOR);
            User admin = login(auth, DemoAccount.ADMIN);
            try (Connection staff = connect("LIBRARY_STAFF")) {
                DeskService desk = new DeskService(new DeskRepository(staff));
                for (User actor : List.of(operator, admin)) {
                    var readers = commands.execute(new ShowUsersCommand(desk, actor)).getReaders();
                    verifyReader(readers, reader.getId(), !demoPasswords.isEmpty());
                    commands.execute(new ShowBorrowRecordsCommand(desk, actor, Page.LOANS));
                    for (Page page : List.of(Page.ALERTS, Page.FORMS, Page.COPIES, Page.RATINGS)) {
                        commands.execute(new ShowReportsCommand(desk, actor, page, books::copyDetails));
                    }
                    console.printf("%s DESK OK - all six staff reports loaded%n", actor.getRole());
                }
            }
        }
        // Verify the management connection without registering a new operator.
        try (Connection manager = connect("LIBRARY_OP_MGR");
             var query = manager.prepareStatement("""
                     SELECT COUNT(*) FROM all_objects
                     WHERE owner='LIBRARY_OWNER' AND object_name='REGISTER_OPERATOR'
                       AND object_type='PROCEDURE' AND status='VALID'
                     """);
             var rows = query.executeQuery()) {
            require(rows.next() && rows.getInt(1) == 1, "Operator registration procedure unavailable.");
            console.printf("MANAGER CONNECTION OK%n");
        }
        console.printf("ORACLE ROLES OK%n");
    }

    static void verifySeed(BookCatalog catalog) throws SQLException {
        require(catalog.books().size() == 5 && catalog.books().stream().allMatch(b ->
                b.totalCopies() == 2 && b.availableCopies() == 2 && b.takeoutCopies() == 2
                && !b.authors().isEmpty() && !b.categories().isEmpty()),
                "Expected five titles with authors, categories and two available copies each.");
    }

    static void verifyReader(List<Row> readers, int readerId, boolean fresh) throws SQLException {
        Row reader = readers.stream().filter(row -> row.readerId() == readerId).findFirst()
                .orElseThrow(() -> new SQLException("The demo reader is missing from Readers."));
        if (fresh) require("SUBSCRIBED".equals(reader.state()), "Check the new demo subscription.");
    }

    private Connection connect(String user) throws SQLException {
        Connection db = DatabaseConnection.getConnection(user, password(user));
        try {
            db.setAutoCommit(false);
            try (var statement = db.createStatement()) {
                statement.execute("SET TRANSACTION READ ONLY");
            }
            return db;
        } catch (SQLException failure) {
            try { db.close(); } catch (SQLException close) { failure.addSuppressed(close); }
            throw failure;
        }
    }

    private User login(AuthenticationService auth, DemoAccount account) throws SQLException {
        String email = account.email();
        char[] saved = demoPasswords.get(account);
        String secret = saved == null ? password(email) : new String(saved);
        var result = commands.execute(new SignInCommand(auth, email, secret)).getUser();
        return result.filter(account.type()::isInstance).filter(u -> email.equalsIgnoreCase(u.getEmail()))
                .orElseThrow(() -> new SQLException("Check login, status and role for " + email));
    }

    private String password(String account) {
        char[] input = console.readPassword("%s password: ", account);
        if (input == null || input.length == 0) throw new IllegalArgumentException("Password required.");
        try { return new String(input); }
        finally { Arrays.fill(input, (char) 0); }
    }

    private static void require(boolean passed, String message) throws SQLException {
        if (!passed) throw new SQLException(message);
    }
}
