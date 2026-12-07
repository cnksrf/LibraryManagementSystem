package com.library.command;

import com.library.model.User;
import com.library.service.UserService;
import java.util.List;

public class ShowUsersCommand implements Command {

    private final UserService userService;
    private List<User> users;

    public ShowUsersCommand(UserService userService) {
        this.userService = userService;
    }

    @Override
    public void execute() {
        users = userService.getUsers();
    }

    public List<User> getUsers() {
        return users;
    }
}