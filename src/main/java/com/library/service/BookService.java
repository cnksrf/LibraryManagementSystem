
package com.library.service;

import com.library.model.Book;
import com.library.model.BookCatalog;
import com.library.model.BorrowRecord;
import com.library.model.CatalogBook;
import com.library.repository.BookRepository;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

// Handles the main book management operations.
public class BookService {

    private static final Logger logger =
            LogManager.getLogger(BookService.class);

    // Temporarily stores books in memory until the database is connected.
    private ArrayList<Book> books = new ArrayList<>();


    // Stores book borrowing records.
    private ArrayList<BorrowRecord> borrowRecords = new ArrayList<>();

    // The caller supplies a repository for the current database connection.
    // No database connection or catalog data is stored in this service.
    public BookCatalog loadCatalog(BookRepository repository) throws SQLException {
        return new BookCatalog(repository.findAll());
    }

    public Optional<CatalogBook> findCatalogBook(BookRepository repository, int bookId)
            throws SQLException {
        return repository.findById(bookId);
    }

    // Filter the loaded catalog without querying Oracle on every keystroke.
    public List<CatalogBook> searchByTitle(BookCatalog catalog, String text) {
        return search(catalog, text, false);
    }

    public List<CatalogBook> searchCatalog(BookCatalog catalog, String text) {
        return search(catalog, text, true);
    }

    private List<CatalogBook> search(BookCatalog catalog, String text, boolean includeDetails) {
        String query = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            return catalog.books();
        }

        return catalog.books().stream()
                .filter(book -> book.title().toLowerCase(Locale.ROOT).contains(query)
                        || (includeDetails && matchesDetails(book, query)))
                .toList();
    }

    private boolean matchesDetails(CatalogBook book, String query) {
        return book.authors().stream().anyMatch(name -> name.toLowerCase(Locale.ROOT).contains(query))
                || book.categories().stream().anyMatch(name -> name.toLowerCase(Locale.ROOT).contains(query));
    }

    // Adds a book if another book with the same ID does not exist.
    public boolean addBook(Book book) {

        for (Book b : books) {
            if (b.getId() == book.getId()) {

                logger.warn("Duplicate book ID: {}", book.getId());
                return false;
            }
        }

        books.add(book);
        logger.info("Book added: {}", book.getId());
        return true;
    }

    // Returns all books stored in the library.
    public ArrayList<Book> getBooks() {
        return books;
    }

    // Searches for a book by ID and returns null if it is not found.
    public Book searchBook(int id) {

        for (Book book : books) {
            if (book.getId() == id) {
                return book;
            }
        }

        return null;
    }

    // Removes a book only if it exists and is not borrowed.
    public boolean removeBook(int id) {

        Book book = searchBook(id);

        if (book != null && !book.isBorrowed()) {
            boolean removed = books.remove(book);

            if (removed) {
                logger.info("Book removed: {}", id);
            }

            return removed;
        }

        logger.warn("Book removal failed: {}", id);
        return false;
    }

    // Marks an available book as borrowed.
    public boolean borrowBook(int id) {

        Book book = searchBook(id);

        if (book != null && !book.isBorrowed()) {
            book.setBorrowed(true);
            return true;
        }

        return false;
    }

    // Marks a borrowed book as available again.
    public boolean returnBook(int id) {

        Book book = searchBook(id);

        if (book != null && book.isBorrowed()) {
            book.setBorrowed(false);
            return true;
        }

        return false;
    }

    // Borrows a book for a specific user.
    public boolean borrowBookForUser(int bookId, int userId) {

        Book book = searchBook(bookId);

        if (book != null && !book.isBorrowed()) {

            book.setBorrowed(true);

            BorrowRecord record = new BorrowRecord(bookId, userId);
            borrowRecords.add(record);
            logger.info("Book {} borrowed by user {}", bookId, userId);

            return true;
        }

        return false;
    }


    // Returns a borrowed book and updates its record.
    public boolean returnBookForUser(int bookId) {

        Book book = searchBook(bookId);

        if (book != null && book.isBorrowed()) {

            for (BorrowRecord record : borrowRecords) {

                if (record.getBookId() == bookId && !record.isReturned()) {

                    record.setReturned(true);
                    book.setBorrowed(false);
                    logger.info("Book returned: {}", bookId);

                    return true;
                }
            }
        }
        logger.warn("Book return failed: {}", bookId);
        return false;
    }


    // Returns all borrowing records.
    public ArrayList<BorrowRecord> getBorrowRecords() {
        return new ArrayList<>(borrowRecords);
    }

    // Returns the total number of books.
    public int getTotalBooks() {
        return books.size();
    }

    // Counts borrowed books.
    public int getBorrowedBooksCount() {
        int count = 0;

        for (Book book : books) {
            if (book.isBorrowed()) {
                count++;
            }
        }

        return count;
    }

    // Counts available books.
    public int getAvailableBooksCount() {
        return getTotalBooks() - getBorrowedBooksCount();
    }

    // Returns all overdue borrowing records.
    public ArrayList<BorrowRecord> getOverdueRecords() {

        ArrayList<BorrowRecord> overdueRecords = new ArrayList<>();

        for (BorrowRecord record : borrowRecords) {
            if (record.isOverdue()) {
                overdueRecords.add(record);
            }
        }

        return overdueRecords;
    }

}
