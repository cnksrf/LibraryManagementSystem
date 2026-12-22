package com.library.database;

import com.library.model.BookCatalog;
import com.library.model.CatalogBook;
import com.library.repository.BookRepository;
import com.library.service.BookService;

import java.io.Console;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;

// Run manually in the terminal to check the catalog with the application account.
public final class CatalogCheck {
    private static final String USER = "LIBRARY_APP";

    private CatalogCheck() {
    }

    public static void main(String[] args) throws SQLException, ClassNotFoundException {
        Class.forName("oracle.jdbc.OracleDriver");
        try (Connection connection = openConnection()) {
            BookRepository repository = new BookRepository(connection);
            BookService service = new BookService();
            BookCatalog catalog = service.loadCatalog(repository);
            String query = String.join(" ", args);
            List<CatalogBook> matches = service.searchCatalog(catalog, query);

            for (CatalogBook book : matches) {
                System.out.printf("%s | %s | %s | %d/%d available%n",
                        book.title(), display(book.authors()), display(book.categories()),
                        book.availableCopies(), book.totalCopies());
            }

            if (!catalog.books().isEmpty()) {
                CatalogBook first = matches.isEmpty() ? catalog.books().get(0) : matches.get(0);
                CatalogBook found = service.findCatalogBook(repository, first.bookId())
                        .orElseThrow(() -> new SQLException("Book lookup returned no result."));
                if (!first.equals(found)) {
                    throw new SQLException("Book details changed between catalog and ID lookup.");
                }
            }

            System.out.println("MATCHES: " + matches.size());
            System.out.println("BOOKS: " + catalog.books().size());
            System.out.println("BOOK_COPIES: " + catalog.totalCopies());
            System.out.println("AVAILABLE: " + catalog.availableCopies());
            System.out.println("AVAILABLE_TITLES: " + catalog.availableTitles());
        }
        System.out.println("CATALOG OK");
        System.out.println("BOOK SERVICE OK");
    }

    private static String display(List<String> values) {
        return values.isEmpty() ? "-" : String.join(", ", values);
    }

    private static Connection openConnection() throws SQLException {
        Console console = System.console();
        if (console == null) {
            throw new IllegalStateException("Run the check in an interactive terminal.");
        }
        char[] password = console.readPassword("%s password: ", USER);
        if (password == null || password.length == 0) {
            throw new IllegalArgumentException("A database password is required.");
        }
        try {
            return DatabaseConnection.getConnection(USER, new String(password));
        } finally {
            Arrays.fill(password, '\0');
        }
    }
}
