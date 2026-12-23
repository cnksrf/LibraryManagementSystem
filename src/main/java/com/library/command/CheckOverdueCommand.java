package com.library.command;

import com.library.model.BorrowRecord;
import com.library.model.Desk.Row;
import com.library.service.BookService;
import com.library.service.DeskReport;
import java.util.List;

public class CheckOverdueCommand implements Command {
    private final Runnable check;
    private List<BorrowRecord> records;
    private List<Row> overdue;

    public CheckOverdueCommand(BookService bookService) {
        check = () -> records = bookService.getOverdueRecords();
    }

    // The Oracle cursor already marks late loans using the database clock.
    public CheckOverdueCommand(List<Row> loans) {
        check = () -> overdue = loans.stream().filter(DeskReport::overdue).toList();
    }

    @Override public void execute() { check.run(); }
    public List<BorrowRecord> getRecords() { return records; }
    public List<Row> getOverdueLoans() { return overdue; }
}
