package com.library.command;

import com.library.model.Book;
import com.library.model.Reader;
import com.library.service.BookService;
import com.library.service.UserService;
import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class CommandCompatibilityTest {
    @Test void originalBookCommandsStillWorkWithoutOracle() {
        var books = new BookService();
        var book = new Book(1,"1984","George Orwell","Fiction");
        var add = new AddBookCommand(books,book);
        Command original = add;
        original.execute();
        assertTrue(add.isSuccessful());
        add.execute();
        assertFalse(add.isSuccessful());
        var show = new ShowBooksCommand(books);
        show.execute();
        assertEquals(List.of(book), show.getBooks());
        var search = new SearchBookCommand(books,1);
        search.execute();
        assertSame(book, search.getResult());
        var borrow = new BorrowBookCommand(books,1,7);
        borrow.execute();
        assertTrue(borrow.isSuccessful());
        var loans = new ShowBorrowRecordsCommand(books);
        loans.execute();
        assertEquals(1, loans.getRecords().size());
        var late = new CheckOverdueCommand(books);
        late.execute();
        assertTrue(late.getRecords().isEmpty());
        var remove = new RemoveBookCommand(books,1);
        remove.execute();
        assertFalse(remove.isSuccessful());
        var giveBack = new ReturnBookCommand(books,1);
        giveBack.execute();
        assertTrue(giveBack.isSuccessful());
        remove.execute();
        assertTrue(remove.isSuccessful());
    }

    @Test void originalReaderAndReportCommandsStillWorkWithoutOracle() {
        var users = new UserService();
        new AddReaderCommand(users,7,"Demo","demo@example.org").execute();
        var op = new AddOperatorCommand(users,8,"Operator","op@example.org");
        op.execute();
        assertTrue(op.isSuccessful());
        var show = new ShowUsersCommand(users);
        show.execute();
        assertEquals(2, show.getUsers().size());
        var find = new SearchUserCommand(users,7);
        find.execute();
        var reader = assertInstanceOf(Reader.class,find.getUser());
        var subscribe = new SubscribeCommand(users,7);
        subscribe.execute();
        var check = new CheckSubscriptionCommand(users,7);
        check.execute();
        assertSame(reader, check.getUser());
        assertTrue(reader.isSubscribed());
        var report = new ShowReportsCommand(new BookService(),users);
        report.execute();
        assertTrue(report.getReport().contains("Active Subscriptions: 1"));
        var unsubscribe = new UnsubscribeCommand(users,7);
        unsubscribe.execute();
        assertTrue(unsubscribe.isSuccessful());
        assertFalse(reader.isSubscribed());
        var remove = new RemoveUserCommand(users,7);
        remove.execute();
        assertTrue(remove.isSuccessful());
    }
}
