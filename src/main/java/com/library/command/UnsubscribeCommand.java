package com.library.command;

import com.library.model.Desk.Action;
import com.library.model.Desk.Page;
import com.library.model.Desk.Row;
import com.library.model.User;
import com.library.service.DeskService;
import com.library.service.UserService;

public class UnsubscribeCommand extends ChangeCommand {
    public UnsubscribeCommand(UserService userService, int id) {
        super(() -> userService.updateSubscription(id, false));
    }

    public UnsubscribeCommand(DeskService service, User actor, Row row) {
        super(() -> service.change(actor, Page.READERS, Action.PAUSE, row));
    }
}
