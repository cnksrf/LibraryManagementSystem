package com.library.command;

import com.library.service.BookService;

public class BorrowBookCommand implements Command {

    private final BookService bookService;
    private final int bookId;
    private final int userId;
    private boolean successful;

    public BorrowBookCommand(BookService bookService,
                             int bookId, int userId) {
        this.bookService = bookService;
        this.bookId = bookId;
        this.userId = userId;
    }

    @Override
    public void execute() {
        successful = bookService.borrowBookForUser(bookId, userId);
    }

    public boolean isSuccessful() {
        return successful;
    }
}