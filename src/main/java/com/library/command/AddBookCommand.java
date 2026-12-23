package com.library.command;

import com.library.model.Book;
import com.library.model.Desk.Edition;
import com.library.model.User;
import com.library.service.BookService;
import com.library.service.DeskService;

public class AddBookCommand extends ChangeCommand {
    public AddBookCommand(BookService bookService, Book book) {
        super(() -> bookService.addBook(book));
    }

    public AddBookCommand(DeskService service, User actor, Edition edition) {
        super(() -> service.add(actor, edition));
    }
}
