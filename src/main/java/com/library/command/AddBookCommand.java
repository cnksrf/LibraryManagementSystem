package com.library.command;

import com.library.model.Book;
import com.library.service.BookService;

public class AddBookCommand implements Command {

    private final BookService bookService;
    private final Book book;
    private boolean successful;

    public AddBookCommand(BookService bookService, Book book) {
        this.bookService = bookService;
        this.book = book;
    }

    @Override
    public void execute() {
        successful = bookService.addBook(book);
    }

    public boolean isSuccessful() {
        return successful;
    }
}