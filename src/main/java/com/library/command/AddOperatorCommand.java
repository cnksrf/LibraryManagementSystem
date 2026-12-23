package com.library.command;

import com.library.model.Operator;
import com.library.model.User;
import com.library.service.OperatorService;
import com.library.service.UserService;

public class AddOperatorCommand implements Command {
    private final CommandProcessor.Operation operation;
    private Operator created;
    private boolean successful;

    public AddOperatorCommand(UserService userService, int id, String name, String email) {
        operation = () -> {
            successful = userService.addOperator(id, name, email);
            if (successful) created = (Operator) userService.findUser(id);
        };
    }

    public AddOperatorCommand(OperatorService service, User admin, String first, String last,
                              String email, String password, String repeat) {
        operation = () -> {
            created = service.create(admin, first, last, email, password, repeat);
            successful = true;
        };
    }

    @Override public void execute() {
        successful = false;
        created = null;
        operation.execute();
    }

    public boolean isSuccessful() { return successful; }
    public Operator getOperator() { return created; }
}
