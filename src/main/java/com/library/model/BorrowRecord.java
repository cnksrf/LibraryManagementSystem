package com.library.model;

// Stores information about a borrowed book.
public class BorrowRecord {

    private int bookId;
    private int userId;
    private boolean returned;

    public BorrowRecord(int bookId, int userId) {
        this.bookId = bookId;
        this.userId = userId;
        this.returned = false;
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
    }

    @Override
    public String toString() {
        String status;

        if (returned) {
            status = "Returned";
        } else {
            status = "Borrowed";
        }

        return "Book ID: " + bookId
                + " - User ID: " + userId
                + " - Status: " + status;
    }
}