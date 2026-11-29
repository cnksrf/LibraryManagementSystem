
package com.library.service;

import com.library.model.Book;
import com.library.model.BorrowRecord;
import java.util.ArrayList;

// Handles the main book management operations.
public class BookService {

    // Temporarily stores books in memory until the database is connected.
    private ArrayList<Book> books = new ArrayList<>();


    // Stores book borrowing records.
    private ArrayList<BorrowRecord> borrowRecords = new ArrayList<>();

    // Adds a book if another book with the same ID does not exist.
    public boolean addBook(Book book) {

        for (Book b : books) {
            if (b.getId() == book.getId()) {
                return false;
            }
        }

        books.add(book);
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
            return books.remove(book);
        }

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

                    return true;
                }
            }
        }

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
