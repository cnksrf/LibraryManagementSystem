package com.library.command;

import com.library.model.Desk.Row;
import com.library.model.User;
import com.library.service.DeskReport;
import com.library.service.UserService;
import java.util.List;
import java.util.Set;

public class CheckSubscriptionCommand implements Command {
    private final Runnable check;
    private User user;
    private Set<Integer> blocked;

    public CheckSubscriptionCommand(UserService userService, int id) {
        check = () -> user = userService.findUser(id);
    }

    // Check all readers from one loan snapshot. Oracle rechecks before unsubscribing.
    public CheckSubscriptionCommand(List<Row> loans) {
        check = () -> blocked = DeskReport.openBorrowers(loans);
    }

    @Override public void execute() { check.run(); }
    public User getUser() { return user; }
    public Set<Integer> getBlockedReaders() { return blocked; }
}
