package com.library.command;

import com.library.service.UserService;

public class RemoveUserCommand implements Command {

    private final UserService userService;
    private final int id;
    private boolean successful;

    public RemoveUserCommand(UserService userService, int id) {
        this.userService = userService;
        this.id = id;
    }

    @Override
    public void execute() {
        successful = userService.removeUser(id);
    }

    public boolean isSuccessful() {
        return successful;
    }
}