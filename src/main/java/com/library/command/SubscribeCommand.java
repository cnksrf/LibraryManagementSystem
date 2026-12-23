package com.library.command;

import com.library.model.Desk.Action;
import com.library.model.Desk.Page;
import com.library.model.Desk.Row;
import com.library.model.User;
import com.library.service.DeskService;
import com.library.service.UserService;

public class SubscribeCommand extends ChangeCommand {
    public SubscribeCommand(UserService userService, int id) {
        super(() -> userService.updateSubscription(id, true));
    }

    public SubscribeCommand(DeskService service, User actor, Row row) {
        super(() -> service.change(actor, Page.READERS, Action.SUBSCRIBE, row));
    }
}
