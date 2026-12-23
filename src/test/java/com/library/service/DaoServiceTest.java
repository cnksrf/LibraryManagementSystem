package com.library.service;

import com.library.model.BookCatalog;
import com.library.model.CatalogBook;
import com.library.model.Operator;
import com.library.model.User;
import com.library.repository.CatalogDao;
import com.library.repository.LoginDao;
import com.library.repository.LoginDao.LoginRow;
import com.library.util.PasswordUtil;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DaoServiceTest {
    private static final CatalogBook FIRST = new CatalogBook(11, "1984", 2, 1,
            List.of("George Orwell"), List.of("Science Fiction"));
    private static final CatalogBook SECOND = new CatalogBook(15, "The Trial", 2, 0,
            List.of("Franz Kafka"), List.of("Classic Literature"));

    private final BookService books = new BookService();
    private final CatalogDao catalog = new CatalogDao() {
        @Override
        public List<CatalogBook> findAll() {
            return List.of(FIRST, SECOND);
        }

        @Override
        public Optional<CatalogBook> findById(int id) {
            return findAll().stream().filter(book -> book.bookId() == id).findFirst();
        }
    };

    @Test
    void countsPhysicalCopiesAndFiltersTitlesByAuthor() throws SQLException {
        BookCatalog result = books.loadCatalog(catalog);
        assertEquals(4, result.totalCopies());
        assertEquals(1, result.availableCopies());
        assertEquals(1L, result.availableTitles());
        assertEquals(List.of(FIRST), books.searchCatalog(result, "  orWELL  "));
        assertEquals(2, result.books().size());
    }

    @Test
    void looksUpByIdAndHandlesMissingBooks() throws SQLException {
        assertEquals(Optional.of(SECOND), books.findCatalogBook(catalog, 15));
        assertTrue(books.findCatalogBook(catalog, 999).isEmpty());
    }

    @Test
    void authenticatesAnOperatorUsingTheInjectedDao() throws SQLException {
        String email = "operator@example.invalid";
        String secret = UUID.randomUUID().toString();
        LoginRow row = new LoginRow(7, "Demo", "Operator", email,
                "Operator", PasswordUtil.hashPassword(secret));
        LoginDao login = address -> email.equals(address) ? Optional.of(row) : Optional.empty();
        AuthenticationService auth = new AuthenticationService(login);

        User user = auth.login(" " + email + " ", secret).orElseThrow();
        assertInstanceOf(Operator.class, user);
        assertEquals(7, user.getId());
        assertEquals(email, user.getEmail());
        assertTrue(auth.login(email, secret + "x").isEmpty());
        assertTrue(auth.login("unknown@example.invalid", secret).isEmpty());
        assertFalse(row.toString().contains(row.passwordHash()));
    }

    @Test
    void invalidInputSkipsLookupAndDatabaseErrorsReachTheCaller() throws SQLException {
        SQLException failure = new SQLException("Lookup unavailable");
        AuthenticationService auth = new AuthenticationService(email -> {
            throw failure;
        });
        String secret = UUID.randomUUID().toString();
        assertTrue(auth.login("  ", secret).isEmpty());
        assertTrue(auth.login("reader@example.invalid", "").isEmpty());
        SQLException actual = assertThrows(SQLException.class,
                () -> auth.login("reader@example.invalid", secret));
        assertSame(failure, actual);
    }
}
