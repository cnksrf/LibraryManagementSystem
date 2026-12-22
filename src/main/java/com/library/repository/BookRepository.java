package com.library.repository;

import com.library.model.CatalogBook;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class BookRepository {
    // Count copies before joining names. UNION ALL keeps authors and categories
    // in separate rows so one author never multiplies another category.
    private static final String CATALOG = """
            SELECT b.book_id, b.title,
                   COALESCE(c.total_copies, 0) AS total_copies,
                   COALESCE(c.available_copies, 0) AS available_copies,
                   d.detail_type, d.detail_name
            FROM books b
            LEFT JOIN (
                SELECT book_id, COUNT(*) AS total_copies,
                       COUNT(CASE WHEN status = 'AVAILABLE' THEN 1 END) AS available_copies
                FROM book_copies
                GROUP BY book_id
            ) c ON c.book_id = b.book_id
            LEFT JOIN (
                SELECT ba.book_id, 'AUTHOR' AS detail_type, a.author_id AS detail_id,
                       TRIM(a.first_name) || ' ' || TRIM(a.last_name) AS detail_name
                FROM library_owner.book_authors ba
                JOIN library_owner.authors a ON a.author_id = ba.author_id
                UNION ALL
                SELECT bc.book_id, 'CATEGORY', cat.category_id, cat.category_name
                FROM library_owner.book_categories bc
                JOIN library_owner.categories cat ON cat.category_id = bc.category_id
            ) d ON d.book_id = b.book_id
            """;

    // Keep each book's rows together, including books that share a title.
    private static final String ORDER = " ORDER BY b.title, b.book_id, d.detail_type, d.detail_id";
    private static final String FIND_ALL = CATALOG + ORDER;
    private static final String FIND_BY_ID = CATALOG + " WHERE b.book_id = ?" + ORDER;

    private final Connection connection;

    // The caller owns the connection and closes it after using the repository.
    public BookRepository(Connection connection) {
        this.connection = connection;
    }

    public List<CatalogBook> findAll() throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(FIND_ALL);
             ResultSet rows = statement.executeQuery()) {
            return readBooks(rows);
        }
    }

    public Optional<CatalogBook> findById(int bookId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(FIND_BY_ID)) {
            statement.setInt(1, bookId);
            try (ResultSet rows = statement.executeQuery()) {
                return readBooks(rows).stream().findFirst();
            }
        }
    }

    private static List<CatalogBook> readBooks(ResultSet rows) throws SQLException {
        List<CatalogBook> books = new ArrayList<>();
        boolean hasRow = rows.next();
        while (hasRow) {
            int id = rows.getInt("book_id");
            String title = rows.getString("title");
            int total = rows.getInt("total_copies");
            int available = rows.getInt("available_copies");
            List<String> authors = new ArrayList<>();
            List<String> categories = new ArrayList<>();

            // A book without linked authors or categories has one row with a null type.
            do {
                String type = rows.getString("detail_type");
                if ("AUTHOR".equals(type)) {
                    authors.add(rows.getString("detail_name"));
                } else if ("CATEGORY".equals(type)) {
                    categories.add(rows.getString("detail_name"));
                }
                hasRow = rows.next();
            } while (hasRow && rows.getInt("book_id") == id);

            books.add(new CatalogBook(id, title, total, available, authors, categories));
        }
        return books;
    }
}
