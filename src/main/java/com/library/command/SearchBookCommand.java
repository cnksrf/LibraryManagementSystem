package com.library.command;

import com.library.model.Book;
import com.library.model.BookCatalog;
import com.library.model.CatalogBook;
import com.library.service.BookService;
import java.util.List;

public class SearchBookCommand implements Command {
    private final Runnable search;
    private Book result;
    private List<CatalogBook> matches;

    public SearchBookCommand(BookService bookService, int id) {
        search = () -> result = bookService.searchBook(id);
    }

    // Only search the current catalog snapshot on the JavaFX thread.
    public SearchBookCommand(BookService bookService, BookCatalog catalog, String query) {
        search = () -> matches = bookService.searchCatalog(catalog, query);
    }

    @Override public void execute() { search.run(); }
    public Book getResult() { return result; }
    public List<CatalogBook> getMatches() { return matches; }
}
