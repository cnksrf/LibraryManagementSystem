package com.library.command;

import com.library.model.Desk.Action;
import com.library.model.Desk.Page;
import com.library.model.Desk.Row;
import com.library.model.User;
import com.library.service.DeskService;
import com.library.service.BookService;

public class ReturnBookCommand extends ChangeCommand {
    public ReturnBookCommand(BookService bookService, int bookId) {
        super(() -> bookService.returnBookForUser(bookId));
    }

    public ReturnBookCommand(DeskService service, User actor, Row row) {
        super(() -> service.change(actor, Page.LOANS, Action.RETURN_COPY, row));
    }
}
