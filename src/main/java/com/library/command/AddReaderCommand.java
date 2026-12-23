package com.library.command;

import com.library.service.DeskService;
import com.library.service.UserService;

public class AddReaderCommand extends ChangeCommand {
    public AddReaderCommand(UserService userService, int id, String name, String email) {
        super(() -> userService.addReader(id, name, email));
    }

    // An Oracle submission creates a pending application. Approval is a separate command.
    public AddReaderCommand(DeskService service, String first, String last, String email,
                            String password, String repeat) {
        super(() -> service.register(first, last, email, password, repeat));
    }
}
