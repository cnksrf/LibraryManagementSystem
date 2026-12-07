package com.library.command;

import com.library.model.BorrowRecord;
import com.library.service.BookService;
import java.util.List;

public class ShowBorrowRecordsCommand implements Command {

    private final BookService bookService;
    private List<BorrowRecord> records;

    public ShowBorrowRecordsCommand(BookService bookService) {
        this.bookService = bookService;
    }

    @Override
    public void execute() {
        records = bookService.getBorrowRecords();
    }

    public List<BorrowRecord> getRecords() {
        return records;
    }
}