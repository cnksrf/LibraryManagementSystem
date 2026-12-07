package com.library.command;

import com.library.service.BookService;

public class RemoveBookCommand implements Command {

    private final BookService bookService;
    private final int id;
    private boolean successful;

    public RemoveBookCommand(BookService bookService, int id) {
        this.bookService = bookService;
        this.id = id;
    }

    @Override
    public void execute() {
        successful = bookService.removeBook(id);
    }

    public boolean isSuccessful() {
        return successful;
    }
}