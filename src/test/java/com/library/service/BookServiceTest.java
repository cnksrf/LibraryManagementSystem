package com.library.service;


import com.library.model.Book;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class BookServiceTest {

    @Test
    void testInitialBookCount() {
        BookService bookService = new BookService();

        assertEquals(0, bookService.getTotalBooks());
    }

    @Test
    void testInitialBorrowedBooks() {
        BookService bookService = new BookService();

        assertEquals(0, bookService.getBorrowedBooksCount());
    }

    @Test
    void testInitialAvailableBooks() {
        BookService bookService = new BookService();

        assertEquals(0, bookService.getAvailableBooksCount());
    }
    @Test
    void testAddBook() {
        BookService bookService = new BookService();

        Book book = new Book(1, "Java", "James", "Programming");
        bookService.addBook(book);

        assertEquals(1, bookService.getTotalBooks());
        assertEquals(1, bookService.getAvailableBooksCount());
    }

    @Test
    void testRemoveBook() {
        BookService bookService = new BookService();

        bookService.addBook(
                new Book(1, "Java", "James", "Programming"));

        bookService.removeBook(1);

        assertEquals(0, bookService.getTotalBooks());
    }

    @Test
    void testBorrowBook() {
        BookService bookService = new BookService();

        bookService.addBook(
                new Book(1, "Java", "James", "Programming"));

        assertTrue(bookService.borrowBookForUser(1, 902));
        assertEquals(1, bookService.getBorrowedBooksCount());
        assertEquals(0, bookService.getAvailableBooksCount());
    }

    @Test
    void testReturnBook() {
        BookService bookService = new BookService();

        bookService.addBook(
                new Book(1, "Java", "James", "Programming"));

        bookService.borrowBookForUser(1, 902);

        assertTrue(bookService.returnBookForUser(1));
        assertEquals(0, bookService.getBorrowedBooksCount());
        assertEquals(1, bookService.getAvailableBooksCount());
    }
}