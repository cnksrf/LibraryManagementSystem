package com.library.command;

import com.library.model.User;
import com.library.service.UserService;

public class CheckSubscriptionCommand implements Command {

    private final UserService userService;
    private final int id;
    private User user;

    public CheckSubscriptionCommand(UserService userService, int id) {
        this.userService = userService;
        this.id = id;
    }

    @Override
    public void execute() {
        user = userService.findUser(id);
    }

    public User getUser() {
        return user;
    }
}