package com.library.command;

import com.library.model.Desk.Page;
import com.library.model.Desk.Row;
import com.library.model.User;
import com.library.service.DeskService;
import com.library.service.UserService;
import java.util.List;

public class ShowUsersCommand implements Command {
    private final CommandProcessor.Operation load;
    private List<User> users;
    private List<Row> readers;

    public ShowUsersCommand(UserService userService) {
        load = () -> users = userService.getUsers();
    }

    public ShowUsersCommand(DeskService service, User actor) {
        load = () -> readers = service.list(actor, Page.READERS);
    }

    @Override public void execute() {
        readers = null;
        load.execute();
    }

    public List<User> getUsers() { return users; }
    public List<Row> getReaders() { return readers; }
}
