package com.library.command;

import com.library.model.Book;
import com.library.service.BookService;

public class SearchBookCommand implements Command {

    private final BookService bookService;
    private final int id;
    private Book result;

    public SearchBookCommand(BookService bookService, int id) {
        this.bookService = bookService;
        this.id = id;
    }

    @Override
    public void execute() {
        result = bookService.searchBook(id);
    }

    public Book getResult() {
        return result;
    }
}