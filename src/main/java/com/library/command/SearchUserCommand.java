package com.library.command;

import com.library.model.Desk.Page;
import com.library.model.Desk.Row;
import com.library.model.User;
import com.library.service.DeskReport;
import com.library.service.UserService;
import java.util.List;

public class SearchUserCommand implements Command {
    private final Runnable search;
    private User user;
    private List<Row> matches;

    public SearchUserCommand(UserService userService, int id) {
        search = () -> user = userService.findUser(id);
    }

    public SearchUserCommand(Page page, List<Row> readers, String status, String query) {
        if (page != Page.READERS && page != Page.RATINGS && page != Page.FORMS) {
            throw new IllegalArgumentException("Select a reader report.");
        }
        search = () -> matches = DeskReport.filter(page, readers, null, status, query);
    }

    @Override public void execute() { search.run(); }
    public User getUser() { return user; }
    public List<Row> getMatches() { return matches; }
}
