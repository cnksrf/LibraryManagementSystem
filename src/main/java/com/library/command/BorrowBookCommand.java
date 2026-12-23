package com.library.command;

import com.library.model.Desk.Action;
import com.library.model.User;
import com.library.service.BookService;
import com.library.service.DeskService;

public class BorrowBookCommand extends ChangeCommand {
    public BorrowBookCommand(BookService bookService, int bookId, int userId) {
        super(() -> bookService.borrowBookForUser(bookId, userId));
    }

    // The reader reserves an eligible copy. Only a separate staff action can issue it.
    public BorrowBookCommand(DeskService service, User reader, Action mode, int bookId) {
        super(() -> service.request(reader, mode, bookId));
    }
}
