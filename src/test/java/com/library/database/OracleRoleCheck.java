package com.library.database;

import com.library.command.CommandProcessor;
import com.library.command.ShowBooksCommand;
import com.library.command.ShowBorrowRecordsCommand;
import com.library.command.ShowReportsCommand;
import com.library.command.ShowUsersCommand;
import com.library.command.SignInCommand;
import com.library.model.Administrator;
import com.library.model.Desk.Page;
import com.library.model.Operator;
import com.library.model.Reader;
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

// Manual integration check for the local XE demo accounts. No writes or password arguments.
public final class OracleRoleCheck {
    private final Console console;
    private final CommandProcessor commands = new CommandProcessor();

    private OracleRoleCheck(Console console) {
        this.console = console;
    }

    public static void main(String[] args) throws SQLException, ClassNotFoundException {
        if (System.console() == null || args.length != 0) {
            throw new IllegalStateException("Use an interactive terminal without arguments.");
        }
        Class.forName("oracle.jdbc.OracleDriver");
        new OracleRoleCheck(System.console()).run();
        System.out.println("ORACLE ROLES OK");
    }

    private void run() throws SQLException {
        try (Connection app = connect("LIBRARY_APP")) {
            AuthenticationService auth = new AuthenticationService(new UserRepository(app));
            BookRepository books = new BookRepository(app);
            Reader reader = login(auth, "reader@example.com", Reader.class);
            var catalog = commands.execute(new ShowBooksCommand(new BookService(), books)).getCatalog();
            require(!catalog.books().isEmpty(), "Empty catalog. Check the installed data.");
            DeskService personal = new DeskService(new DeskRepository(app));
            var loans = commands.execute(new ShowBorrowRecordsCommand(personal, reader, Page.MY_LOANS)).getLoans();
            require(loans.stream().allMatch(row -> row.readerId() == reader.getId()),
                    "MY_LOANS returned a record for another reader.");
            console.printf("READER OK - %d titles, %d copies, %d personal loans%n",
                    catalog.books().size(), catalog.totalCopies(), loans.size());

            Operator operator = login(auth, "operator@example.com", Operator.class);
            Administrator admin = login(auth, "admin@example.com", Administrator.class);
            try (Connection staff = connect("LIBRARY_STAFF")) {
                DeskService desk = new DeskService(new DeskRepository(staff));
                for (User actor : List.of(operator, admin)) {
                    var readers = commands.execute(new ShowUsersCommand(desk, actor)).getReaders();
                    require(readers.stream().anyMatch(row -> row.readerId() == reader.getId()),
                            "The demo reader is missing from Readers.");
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

    private <T extends User> T login(AuthenticationService auth, String email, Class<T> role)
            throws SQLException {
        var result = commands.execute(new SignInCommand(auth, email, password(email))).getUser();
        return result.filter(role::isInstance).filter(u -> email.equalsIgnoreCase(u.getEmail()))
                .map(role::cast).orElseThrow(() -> new SQLException("Check login, status and role for " + email));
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
