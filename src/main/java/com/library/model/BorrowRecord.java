package com.library.model;

import java.time.LocalDate;

// Stores information about a borrowed book.
public class BorrowRecord {

    private int bookId;
    private int userId;
    private boolean returned;
    private LocalDate borrowDate;
    private LocalDate dueDate;
    private LocalDate returnDate;

    public BorrowRecord(int bookId, int userId) {
        this.bookId = bookId;
        this.userId = userId;
        this.returned = false;
        this.borrowDate = LocalDate.now();
        this.dueDate = borrowDate.plusDays(14);
        this.returnDate = null;
    }

    public int getBookId() {
        return bookId;
    }

    public int getUserId() {
        return userId;
    }

    public boolean isReturned() {
        return returned;
    }

    public void setReturned(boolean returned) {
        this.returned = returned;

        if (returned) {
            this.returnDate = LocalDate.now();
        } else {
            this.returnDate = null;
        }
    }

    @Override
    public String toString() {
        return "Book ID: " + bookId
                + " - User ID: " + userId
                + " - Borrow Date: " + borrowDate
                + " - Due Date: " + dueDate
                + " - Return Date: "
                + (returnDate == null ? "-" : returnDate)
                + " - Status: "
                + (returned ? "Returned" : "Borrowed");
    }

    public LocalDate getBorrowDate() {
        return borrowDate;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public LocalDate getReturnDate() {
        return returnDate;
    }

    // Checks if the book is overdue.
    public boolean isOverdue() {
        return !returned && LocalDate.now().isAfter(dueDate);
    }
}