package com.library.command;

import com.library.model.*;
import com.library.model.Desk.*;
import com.library.repository.CatalogDao;
import com.library.repository.DeskDao;
import com.library.repository.LoginDao;
import com.library.service.AuthenticationService;
import com.library.service.BookService;
import com.library.service.DeskService;
import com.library.service.OperatorService;
import com.library.util.PasswordUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.StringWriter;
import java.sql.SQLException;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

final class PortalCommandTest {
    private final CommandProcessor processor = new CommandProcessor();
    private final Reader reader = new Reader(1, "Reader", "reader@example.org");
    private final Operator operator = new Operator(2, "Operator", "op@example.org");
    private final Administrator admin = new Administrator(3, "Admin", "admin@example.org");
    private final RecordingDao dao = new RecordingDao();
    private final DeskService service = new DeskService(dao);

    private record Write(User actor, Action action, int target) {}

    private static final class RecordingDao implements DeskDao {
        final List<Write> writes = new ArrayList<>();
        List<Row> rows = List.of();
        Page page;
        User actor;
        SQLException failure;
        Edition edition;
        String email, hash;
        int attempts;

        @Override public List<Row> list(User actor, Page page) throws SQLException {
            if (failure != null) throw failure;
            this.actor = actor;
            this.page = page;
            return rows;
        }

        @Override public void change(User actor, Action action, int target) throws SQLException {
            attempts++;
            if (failure != null) throw failure;
            writes.add(new Write(actor, action, target));
        }

        @Override public void add(User actor, Edition book) {
            this.actor = actor;
            edition = book;
        }

        @Override public void register(String first, String last, String email, String hash) {
            this.email = email;
            this.hash = hash;
        }
    }

    @ParameterizedTest
    @CsvSource({
        "ACCEPT,       FORMS,   PENDING,    ApproveReaderCommand",
        "REJECT,       FORMS,   PENDING,    RejectReaderCommand",
        "SUBSCRIBE,    READERS, INACTIVE,   SubscribeCommand",
        "PAUSE,        READERS, SUBSCRIBED, UnsubscribeCommand",
        "ISSUE,        LOANS,   REQUESTED,  ApproveLoanCommand",
        "DECLINE,      LOANS,   REQUESTED,  DeclineLoanCommand",
        "RETURN_COPY,  LOANS,   ON_LOAN,    ReturnBookCommand",
        "ARCHIVE_COPY, COPIES,  AVAILABLE,  ArchiveCopyCommand",
        "WRITE_OFF,    COPIES,  ROOM ONLY,  RemoveBookCommand"
    })
    void staffDispatchIsDeferredAndExecutesOnce(Action action, Page page, String state, String expected)
            throws SQLException {
        var row = new Row(44, state, "Record", "Details", 15);
        var command = DeskCommands.forAction(service, operator, page, action, row);
        assertEquals(expected, command.getClass().getSimpleName());
        assertTrue(dao.writes.isEmpty());
        assertFalse(command.isSuccessful());
        assertSame(command, processor.execute(command));
        assertTrue(command.isSuccessful());
        assertEquals(List.of(new Write(operator, action, 44)), dao.writes);
        assertEquals(1, dao.attempts);
    }

    @Test void commandCreationAndExecutionRespectPageStateAndRole() {
        Row pending = new Row(21, "REQUESTED", "One", "");
        assertThrows(IllegalArgumentException.class, () ->
                DeskCommands.forAction(service, operator, Page.READERS, Action.ISSUE, pending));
        assertThrows(IllegalArgumentException.class, () ->
                DeskCommands.forAction(service, reader, null, Action.TAKEOUT, pending));
        assertThrows(IllegalArgumentException.class, () ->
                processor.execute(new ReturnBookCommand(service, operator, pending)));
        assertThrows(IllegalArgumentException.class, () ->
                processor.execute(new RemoveBookCommand(service, operator, new Row(5,"BORROWED","Book",""))));
        for (User actor : List.of(reader, admin)) {
            var issue = DeskCommands.forAction(service, actor, Page.LOANS, Action.ISSUE, pending);
            assertThrows(SecurityException.class, () -> processor.execute(issue));
            assertFalse(issue.isSuccessful());
        }
        assertEquals(0, dao.attempts);
    }

    @ParameterizedTest
    @EnumSource(value = Action.class, names = {"ROOM", "TAKEOUT"})
    void borrowingRequestsNeverIssueALoan(Action mode) throws SQLException {
        var request = new BorrowBookCommand(service, reader, mode, 11);
        assertTrue(processor.execute(request).isSuccessful());
        assertEquals(List.of(new Write(reader, mode, 11)), dao.writes);
        assertThrows(IllegalArgumentException.class, () ->
                processor.execute(new BorrowBookCommand(service, reader, Action.ISSUE, 11)));
        assertThrows(SecurityException.class, () ->
                processor.execute(new BorrowBookCommand(service, operator, mode, 11)));
        assertEquals(1, dao.attempts);
    }

    @Test void driverFailureKeepsOriginalCodeAndCannotReuseEarlierSuccess() throws SQLException {
        var cmd = new UnsubscribeCommand(service, operator, new Row(19,"SUBSCRIBED","Reader",""));
        processor.execute(cmd);
        assertTrue(cmd.isSuccessful());
        dao.failure = new SQLException("Resolve open loans first", "72000", 20506);
        dao.failure.addSuppressed(new SQLException("Rollback failed"));
        SQLException received = assertThrows(SQLException.class, () -> processor.execute(cmd));
        assertSame(dao.failure, received);
        assertEquals(20506, received.getErrorCode());
        assertEquals(1, received.getSuppressed().length);
        assertFalse(cmd.isSuccessful());
        assertEquals(1, dao.writes.size());
        assertEquals(2, dao.attempts);
    }

    @Test void processorDoesNotAddAnotherRetryForContention() {
        dao.failure = new SQLException("No eligible copy", "72000", 20509);
        var request = new BorrowBookCommand(service, reader, Action.TAKEOUT, 1);
        assertSame(dao.failure, assertThrows(SQLException.class, () -> processor.execute(request)));
        assertEquals(2, dao.attempts);
        assertFalse(request.isSuccessful());
    }

    @Test void newBookStillGoesThroughValidationAndNormalization() throws SQLException {
        var input = new Edition(" inv-01 ", " The Trial ", "Franz", "Kafka", "Classic", 1925);
        assertThrows(SecurityException.class, () -> processor.execute(new AddBookCommand(service, admin, input)));
        assertNull(dao.edition);
        assertTrue(processor.execute(new AddBookCommand(service, operator, input)).isSuccessful());
        assertSame(operator, dao.actor);
        assertEquals("INV-01", dao.edition.inventory());
        assertEquals("The Trial", dao.edition.title());
    }

    @Test void applicationCreatesAPendingProfileWithoutGrantingMembership() throws SQLException {
        String password = UUID.randomUUID().toString();
        var apply = new AddReaderCommand(service, "Lina", "Fox", " LINA@EXAMPLE.ORG ", password, password);
        assertNull(dao.hash);
        assertTrue(processor.execute(apply).isSuccessful());
        assertEquals("lina@example.org", dao.email);
        assertNotEquals(password, dao.hash);
        assertTrue(PasswordUtil.verifyPassword(password, dao.hash));
        assertTrue(dao.writes.isEmpty());
    }

    @Test void onlyAdministratorCanCreateOperatorAndIdComesFromTheDao() throws SQLException {
        String password = UUID.randomUUID().toString();
        var operators = new OperatorService((actor,first,last,email,hash) -> {
            assertSame(admin, actor);
            assertNotEquals(password, hash);
            return 77;
        });
        var denied = new AddOperatorCommand(operators, operator,"Test","User","t@example.org",password,password);
        assertThrows(SecurityException.class, () -> processor.execute(denied));
        assertFalse(denied.isSuccessful());
        var create = new AddOperatorCommand(operators,admin,"Test","User","t@example.org",password,password);
        assertEquals(77, processor.execute(create).getOperator().getId());
        assertTrue(create.isSuccessful());
    }

    @Test void loginUsesTheAuthenticationService() throws SQLException {
        String password = UUID.randomUUID().toString();
        String hash = PasswordUtil.hashPassword(password);
        var auth = new AuthenticationService(email -> Optional.of(
                new LoginDao.LoginRow(9,"Test","User",email,"Reader",hash)));
        var valid = processor.execute(new SignInCommand(auth,reader.getEmail(),password)).getUser();
        assertInstanceOf(Reader.class,valid.orElseThrow());
        assertTrue(processor.execute(new SignInCommand(auth,reader.getEmail(),"incorrect")).getUser().isEmpty());
    }

    @Test void catalogSearchUsesTheLoadedBooksWithoutAnotherRead() throws SQLException {
        var trial = new CatalogBook(5,"The Trial",2,1,List.of("Franz Kafka"),List.of("Classic"),0);
        var repository = new CatalogDao() {
            int reads;
            @Override public List<CatalogBook> findAll() {
                reads++;
                return List.of(trial, new CatalogBook(6,"1984",2,2));
            }
            @Override public Optional<CatalogBook> findById(int id) { throw new AssertionError(); }
        };
        BookService books = new BookService();
        var catalog = processor.execute(new ShowBooksCommand(books,repository)).getCatalog();
        var search = new SearchBookCommand(books,catalog,"kafka");
        search.execute();
        assertEquals(List.of(trial), search.getMatches());
        assertEquals(0, search.getMatches().getFirst().takeoutCopies());
        assertEquals(1, repository.reads);
    }

    @Test void loanHistoryAndRemindersRespectTheLoggedInReader() throws SQLException {
        dao.rows = List.of(new Row(12,"ON_LOAN","OVERDUE  /  Title  /  INV-1","ROOM",1),
                           new Row(13,"RETURNED","Title  /  INV-2","TAKEOUT",1));
        var mine = new ShowBorrowRecordsCommand(service,reader,Page.MY_LOANS);
        var rows = processor.execute(mine).getLoans();
        assertSame(reader, dao.actor);
        assertEquals(Page.MY_LOANS, dao.page);
        assertEquals(List.of(rows.getFirst()), processor.execute(new CheckOverdueCommand(rows)).getOverdueLoans());
        assertEquals(Set.of(1), processor.execute(new CheckSubscriptionCommand(rows)).getBlockedReaders());
        assertThrows(SecurityException.class, () ->
                processor.execute(new ShowBorrowRecordsCommand(service,reader,Page.LOANS)));
        assertThrows(SecurityException.class, () -> processor.execute(new ShowUsersCommand(service,reader)));
    }

    @Test void ratingsAndHistoryShareTheExistingReaderCursor() throws SQLException {
        Row loyal = new Row(1,"SUBSCRIBED","Ada","Approved  /  Loans 4  /  Loyal",1);
        Row late = new Row(2,"SUBSCRIBED","Ben","Approved  /  Loans 1  /  Non-loyal",2);
        dao.rows = List.of(loyal,late);
        assertEquals(dao.rows, processor.execute(new ShowUsersCommand(service,operator)).getReaders());
        var report = new ShowReportsCommand(service, admin, Page.RATINGS, () -> {throw new AssertionError();});
        List<Row> rows = processor.execute(report).getRows();
        assertEquals(Page.READERS, dao.page);
        var search = new SearchUserCommand(Page.RATINGS, rows, "All", "loyal");
        search.execute();
        assertEquals(List.of(loyal), search.getMatches());
        StringWriter output = new StringWriter();
        processor.execute(new ExportReportCommand(admin, Page.RATINGS, search.getMatches(), output));
        assertTrue(output.toString().contains("Ada"));
        assertFalse(output.toString().contains("Ben"));
        assertThrows(SecurityException.class, () ->
                processor.execute(new ExportReportCommand(reader, Page.RATINGS, rows, new StringWriter())));
    }

    @Test void copyDetailsAreLoadedOnlyAfterStaffPermissionIsChecked() throws SQLException {
        dao.rows = List.of(new Row(10, "AVAILABLE","INV-1  /  1984","1949"));
        var denied = new ShowReportsCommand(service,reader,Page.COPIES,() -> {throw new AssertionError();});
        assertThrows(SecurityException.class, () -> processor.execute(denied));
        var copies = new ShowReportsCommand(service,operator,Page.COPIES,() -> Map.of(10,"George Orwell"));
        assertEquals("1949  /  George Orwell", processor.execute(copies).getRows().getFirst().detail());
        dao.failure = new SQLException("Connection lost");
        assertThrows(SQLException.class, () -> processor.execute(copies));
        assertNull(copies.getRows());
    }
}
