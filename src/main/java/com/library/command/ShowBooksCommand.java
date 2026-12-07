package com.library.command;

import com.library.model.Book;
import com.library.service.BookService;
import java.util.List;

public class ShowBooksCommand implements Command {

    private final BookService bookService;
    private List<Book> books;

    public ShowBooksCommand(BookService bookService) {
        this.bookService = bookService;
    }

    @Override
    public void execute() {
        books = bookService.getBooks();
    }

    public List<Book> getBooks() {
        return books;
    }
}