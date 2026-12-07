package com.library.command;

import com.library.service.BookService;
import com.library.service.UserService;

public class ShowReportsCommand implements Command {

    private final BookService bookService;
    private final UserService userService;
    private String report;

    public ShowReportsCommand(BookService bookService,
                              UserService userService) {
        this.bookService = bookService;
        this.userService = userService;
    }

    @Override
    public void execute() {
        report = "Total Books: " + bookService.getTotalBooks()
                + "\nBorrowed Books: " + bookService.getBorrowedBooksCount()
                + "\nAvailable Books: " + bookService.getAvailableBooksCount()
                + "\nTotal Users: " + userService.getTotalUsers()
                + "\nActive Subscriptions: "
                + userService.getActiveSubscriptionsCount();
    }

    public String getReport() {
        return report;
    }
}