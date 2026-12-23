package com.library.command;

import com.library.model.Desk.Page;
import com.library.model.Desk.Row;
import com.library.model.User;
import com.library.service.BookService;
import com.library.service.DeskReport;
import com.library.service.DeskService;
import com.library.service.UserService;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

public class ShowReportsCommand implements Command {
    @FunctionalInterface
    public interface CopyDetails {
        Map<Integer, String> load() throws SQLException;
    }

    private final CommandProcessor.Operation load;
    private String report;
    private List<Row> rows;

    public ShowReportsCommand(BookService bookService, UserService userService) {
        load = () -> report = "Total Books: " + bookService.getTotalBooks()
                + "\nBorrowed Books: " + bookService.getBorrowedBooksCount()
                + "\nAvailable Books: " + bookService.getAvailableBooksCount()
                + "\nTotal Users: " + userService.getTotalUsers()
                + "\nActive Subscriptions: " + userService.getActiveSubscriptionsCount();
    }

    public ShowReportsCommand(DeskService service, User actor, Page page, CopyDetails copyDetails) {
        load = () -> {
            List<Row> result = service.list(actor, page);
            if (page == Page.COPIES) {
                var details = copyDetails.load();
                result = result.stream().map(row -> details.containsKey(row.id())
                        ? new Row(row.id(), row.state(), row.title(),
                                row.detail() + "  /  " + details.get(row.id()), row.readerId())
                        : row).toList();
            }
            rows = result;
            report = DeskReport.summary(page, rows);
        };
    }

    @Override public void execute() {
        report = null;
        rows = null;
        load.execute();
    }

    public String getReport() { return report; }
    public List<Row> getRows() { return rows; }
}
