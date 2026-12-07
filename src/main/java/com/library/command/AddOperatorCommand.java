package com.library.command;

import com.library.service.UserService;

public class AddOperatorCommand implements Command {

    private final UserService userService;
    private final int id;
    private final String name;
    private final String email;
    private boolean successful;

    public AddOperatorCommand(UserService userService,
                              int id, String name, String email) {
        this.userService = userService;
        this.id = id;
        this.name = name;
        this.email = email;
    }

    @Override
    public void execute() {
        successful = userService.addOperator(id, name, email);
    }

    public boolean isSuccessful() {
        return successful;
    }
}