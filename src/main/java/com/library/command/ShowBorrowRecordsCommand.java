package com.library.command;

import com.library.model.BorrowRecord;
import com.library.model.Desk.Page;
import com.library.model.Desk.Row;
import com.library.model.User;
import com.library.service.BookService;
import com.library.service.DeskService;
import java.util.List;

public class ShowBorrowRecordsCommand implements Command {
    private final CommandProcessor.Operation load;
    private List<BorrowRecord> records;
    private List<Row> loans;

    public ShowBorrowRecordsCommand(BookService bookService) {
        load = () -> records = bookService.getBorrowRecords();
    }

    public ShowBorrowRecordsCommand(DeskService service, User actor, Page page) {
        if (page != Page.MY_LOANS && page != Page.LOANS) {
            throw new IllegalArgumentException("Select a loan report.");
        }
        load = () -> loans = service.list(actor, page);
    }

    @Override public void execute() {
        loans = null;
        load.execute();
    }

    public List<BorrowRecord> getRecords() { return records; }
    public List<Row> getLoans() { return loans; }
}
