package com.library.command;

import com.library.service.BookService;

public class ReturnBookCommand implements Command {

    private final BookService bookService;
    private final int bookId;
    private boolean successful;

    public ReturnBookCommand(BookService bookService, int bookId) {
        this.bookService = bookService;
        this.bookId = bookId;
    }

    @Override
    public void execute() {
        successful = bookService.returnBookForUser(bookId);
    }

    public boolean isSuccessful() {
        return successful;
    }
}