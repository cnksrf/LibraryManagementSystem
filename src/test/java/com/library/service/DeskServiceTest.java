package com.library.service;

import com.library.model.*;
import com.library.model.Desk.*;
import com.library.repository.DeskDao;
import com.library.util.PasswordUtil;
import org.junit.jupiter.api.Test;
import java.sql.SQLException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

final class DeskServiceTest {
    private final Reader reader = new Reader(1,"Reader","r@example.org");
    private final Operator operator = new Operator(2,"Operator","o@example.org");
    private final Administrator admin = new Administrator(3,"Admin","a@example.org");
    private final Stub dao = new Stub();
    private final DeskService service = new DeskService(dao);
    private final Row pending = new Row(4,"REQUESTED","Trial","ROOM");

    private static final class Stub implements DeskDao {
        User actor;
        Page page;
        int attempts;
        SQLException conflict;
        boolean repeat;
        Action action;
        int target;
        String hash;
        String email;
        Edition added;
        public List<Row> list(User actor, Page page) { this.actor = actor; this.page = page; return List.of(); }
        public void register(String first, String last, String email, String hash) {
            this.email = email;
            this.hash = hash;
        }
        public void change(User actor, Action action, int target) throws SQLException {
            attempts++;
            if (conflict != null && (attempts == 1 || repeat)) throw conflict;
            this.actor = actor;
            this.action = action;
            this.target = target;
        }
        public void add(User actor, Edition book) { added = book; }
    }

    @Test void applicationNeverSendsPlaintextToTheDao() throws SQLException {
        String secret = UUID.randomUUID().toString();
        service.register("  Ada","Lovelace"," ADA@EXAMPLE.ORG ",secret,secret);
        assertEquals("ada@example.org",dao.email);
        assertNotEquals(secret,dao.hash);
        assertTrue(PasswordUtil.verifyPassword(secret,dao.hash));
    }
    @Test void rejectsInvalidApplication() {
        assertThrows(IllegalArgumentException.class, () -> service.register("N","A","no-at","x","x"));
        assertThrows(IllegalArgumentException.class, () -> service.register("N","A","n@a.com","x","y"));
        assertNull(dao.hash);
    }
    @Test void readersCanOnlyViewTheirOwnLoans() throws SQLException {
        for (Page page : Page.values()) {
            if (page != Page.MY_LOANS)
                assertThrows(SecurityException.class, () -> service.list(reader,page));
        }
        assertNull(dao.actor);
        service.list(reader,Page.MY_LOANS);
        assertSame(reader,dao.actor);
    }
    @Test void administratorCanReadButCannotIssueOrSubscribe() throws SQLException {
        service.list(admin,Page.READERS);
        assertSame(admin,dao.actor);
        assertThrows(SecurityException.class, () -> service.change(admin,Page.LOANS,Action.ISSUE,pending));
        assertThrows(SecurityException.class, () -> service.change(admin,Page.READERS,Action.SUBSCRIBE,
                new Row(1,"INACTIVE","Reader","")));
        assertNull(dao.action);
    }
    @Test void requestsSupportBothModesAndKeepBookId() throws SQLException {
        for (Action mode : List.of(Action.TAKEOUT,Action.ROOM)) {
            service.request(reader,mode,19);
            assertEquals(mode,dao.action);
            assertEquals(19,dao.target);
            assertSame(reader,dao.actor);
        }
    }
    @Test void requestsCannotBypassApproval() {
        assertThrows(IllegalArgumentException.class, () -> service.request(reader,Action.ISSUE,1));
        assertThrows(SecurityException.class, () -> service.change(reader,Page.LOANS,Action.ISSUE,pending));
        assertThrows(SecurityException.class, () -> service.request(operator,Action.ROOM,1));
        assertNull(dao.action);
    }
    @Test void disallowsWrongPageAndWrongLoanState() {
        assertThrows(IllegalArgumentException.class, () -> service.change(operator,Page.COPIES,Action.ISSUE,pending));
        assertThrows(IllegalArgumentException.class, () -> service.change(operator,Page.LOANS,Action.RETURN_COPY,pending));
        assertThrows(IllegalArgumentException.class, () -> service.change(operator,Page.LOANS,Action.DECLINE,null));
        assertNull(dao.action);
    }
    @Test void issuesThenAcceptsReturnForActiveLoan() throws SQLException {
        service.change(operator,Page.LOANS,Action.ISSUE,pending);
        assertEquals(Action.ISSUE,dao.action);
        assertEquals(pending.id(),dao.target);
        Row active = new Row(4,"ON_LOAN","Trial","ROOM");
        service.change(operator,Page.LOANS,Action.RETURN_COPY,active);
        assertEquals(Action.RETURN_COPY,dao.action);
        assertFalse(Action.DECLINE.accepts(active));
        assertFalse(Action.RETURN_COPY.accepts(new Row(4,"RETURNED","Trial","ROOM")));
    }
    @Test void subscriptionAndFormStatesAreDistinct() throws SQLException {
        service.change(operator,Page.FORMS,Action.ACCEPT,new Row(1,"PENDING","Ada",""));
        assertEquals(Action.ACCEPT,dao.action);
        service.change(operator,Page.READERS,Action.PAUSE,new Row(1,"SUBSCRIBED","Ada",""));
        assertEquals(Action.PAUSE,dao.action);
        service.change(operator,Page.READERS,Action.SUBSCRIBE,new Row(1,"INACTIVE","Ada",""));
        assertEquals(Action.SUBSCRIBE,dao.action);
    }
    @Test void noArchiveOrWriteOffDuringALoan() {
        for (String state : List.of("RESERVED","BORROWED","WRITTEN_OFF")) {
            Row r = new Row(4,state,"Trial","");
            assertFalse(Action.ARCHIVE_COPY.accepts(r));
            assertFalse(Action.WRITE_OFF.accepts(r));
        }
    }
    @Test void validatesAnEditionAndNormalizesItsInventoryNumber() throws SQLException {
        Edition edition = new Edition(" inv-011 "," The Trial ","Franz","Kafka","Classic",1925);
        assertThrows(SecurityException.class, () -> service.add(reader,edition));
        assertThrows(IllegalArgumentException.class, () -> service.add(operator,
                new Edition("N","T","A","B","G",9999)));
        assertNull(dao.added);
        service.add(operator,edition);
        assertEquals("INV-011",dao.added.inventory());
        assertEquals("The Trial",dao.added.title());
    }
    @Test void inMemoryLoanPeriodAlsoUsesThirtyDays() {
        BorrowRecord r = new BorrowRecord(7,3);
        assertEquals(30L,ChronoUnit.DAYS.between(r.getBorrowDate(),r.getDueDate()));
    }

    @Test void ratingsUseExistingReaderCursorForStaffOnly() throws SQLException {
        service.list(operator, Page.RATINGS);
        assertEquals(Page.READERS, dao.page);
        service.list(admin, Page.RATINGS);
        assertEquals(Page.READERS, dao.page);
        assertThrows(SecurityException.class, () -> service.list(reader, Page.RATINGS));
    }

    @Test void competingReservationCanUseAnotherCopy() throws SQLException {
        dao.conflict = new SQLException("Refresh and retry", "72000", 20509);
        service.request(reader, Action.TAKEOUT, 9);
        assertEquals(2, dao.attempts);
        assertEquals(9, dao.target);
        assertEquals(Action.TAKEOUT, dao.action);
    }

    @Test void noCopiesLeftStopsAfterOneRetry() {
        dao.conflict = new SQLException("No eligible copy", "72000", 20509);
        dao.repeat = true;
        assertSame(dao.conflict, assertThrows(SQLException.class, () -> service.request(reader, Action.ROOM, 9)));
        assertEquals(2, dao.attempts);
    }

    @Test void uncertainRollbackNeverReplaysRequest() {
        dao.conflict = new SQLException("No eligible copy", "72000", 20509);
        dao.conflict.addSuppressed(new SQLException("Rollback failed"));
        assertThrows(SQLException.class, () -> service.request(reader, Action.TAKEOUT, 5));
        assertEquals(1, dao.attempts);
    }

    @Test void noRetryForMembershipDuplicateOrConnectionErrors() {
        for (int code : List.of(20507,20508,17002,30006)) {
            dao.conflict = new SQLException("Rejected", "72000", code);
            dao.attempts = 0;
            assertSame(dao.conflict, assertThrows(SQLException.class, () -> service.request(reader, Action.TAKEOUT, 5)));
            assertEquals(1, dao.attempts);
        }
    }
}
