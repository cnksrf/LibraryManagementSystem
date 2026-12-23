package com.library.command;

import com.library.model.Desk.Action;
import com.library.model.Desk.Page;
import com.library.model.Desk.Row;
import com.library.model.User;
import com.library.service.DeskService;
import com.library.service.BookService;

public class RemoveBookCommand extends ChangeCommand {
    public RemoveBookCommand(BookService bookService, int id) {
        super(() -> bookService.removeBook(id));
    }

    // Write off one physical copy and preserve the book and its loan history.
    public RemoveBookCommand(DeskService service, User actor, Row row) {
        super(() -> service.change(actor, Page.COPIES, Action.WRITE_OFF, row));
    }
}
