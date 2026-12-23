package com.library.command;

import com.library.model.Book;
import com.library.model.BookCatalog;
import com.library.repository.CatalogDao;
import com.library.service.BookService;
import java.util.List;

public class ShowBooksCommand implements Command {
    private final CommandProcessor.Operation load;
    private List<Book> books;
    private BookCatalog catalog;

    public ShowBooksCommand(BookService bookService) {
        load = () -> books = bookService.getBooks();
    }

    public ShowBooksCommand(BookService bookService, CatalogDao catalogDao) {
        load = () -> catalog = bookService.loadCatalog(catalogDao);
    }

    @Override public void execute() {
        catalog = null;
        load.execute();
    }

    public List<Book> getBooks() { return books; }
    public BookCatalog getCatalog() { return catalog; }
}
