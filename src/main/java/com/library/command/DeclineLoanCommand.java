package com.library.command;

import com.library.model.Desk.Action;
import com.library.model.Desk.Page;
import com.library.model.Desk.Row;
import com.library.model.User;
import com.library.service.DeskService;

public final class DeclineLoanCommand extends ChangeCommand {
    public DeclineLoanCommand(DeskService service, User actor, Row row) {
        super(() -> service.change(actor, Page.LOANS, Action.DECLINE, row));
    }
}
