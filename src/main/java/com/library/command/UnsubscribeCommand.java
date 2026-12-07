package com.library.command;

import com.library.service.UserService;

public class UnsubscribeCommand implements Command {

    private final UserService userService;
    private final int id;
    private boolean successful;

    public UnsubscribeCommand(UserService userService, int id) {
        this.userService = userService;
        this.id = id;
    }

    @Override
    public void execute() {
        successful = userService.updateSubscription(id, false);
    }

    public boolean isSuccessful() {
        return successful;
    }
}