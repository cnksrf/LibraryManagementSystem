package com.library.service;

import com.library.model.Administrator;
import com.library.model.Operator;
import com.library.model.Reader;
import com.library.model.Desk.*;
import org.junit.jupiter.api.Test;

import java.io.StringWriter;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

final class DeskReportTest {
    private final Row loyal = new Row(7, "SUBSCRIBED", "Ada  /  ada@example.com",
            "Approved 03 Jan 2026  /  Loans 4  /  Loyal", 7);
    private final Row late = new Row(8, "INACTIVE", "Noname  /  loyal@example.org",
            "Approved 02 Feb 2026  /  Loans 3  /  Non-loyal", 8);
    private final Row newReader = new Row(9, "SUBSCRIBED", "John  /  john@example.com",
            "Approved date unknown  /  Loans 0  /  Unrated", 9);
    private final List<Row> readers = List.of(loyal, late, newReader);
    private final Row overdue = new Row(1, "ON_LOAN", "OVERDUE  /  1984  /  INV-1", "TAKEOUT", 8);
    private final Row current = new Row(2, "ON_LOAN", "Overdue fines  /  INV-2", "ROOM", 7);
    private final Row pending = new Row(3, "REQUESTED", "1984  /  INV-3", "TAKEOUT", 9);
    private final Row returned = new Row(4, "RETURNED", "1984  /  INV-4", "TAKEOUT", 7);
    private final List<Row> loans = List.of(overdue,current,pending,returned);

    @Test void loyalNeverMatchesNonLoyalEvenInTheEmail() {
        for (var page : List.of(Page.READERS, Page.RATINGS)) {
            assertEquals(List.of(loyal), DeskReport.filter(page, readers, null, "All", " LOyAl "));
            assertEquals(List.of(late), DeskReport.filter(page, readers, null, "All", "non-loyal"));
            assertEquals(List.of(newReader), DeskReport.filter(page, readers, null, "All", "unrated"));
        }
    }

    @Test void dropDownAndTextAreCombined() {
        assertEquals(List.of(loyal), DeskReport.filter(Page.RATINGS, readers, null, "Loyal", "ada@"));
        assertTrue(DeskReport.filter(Page.READERS, readers, null, "Inactive", "Ada").isEmpty());
        assertEquals(List.of(late), DeskReport.filter(Page.READERS, readers, null, "Inactive", "loyal@"));
    }

    @Test void summarySeparatesEachRating() {
        assertEquals("1 loyal     ·     1 non-loyal     ·     1 unrated", DeskReport.summary(Page.RATINGS, readers));
        assertEquals("", DeskReport.summary(Page.LOANS, List.of()));
    }

    @Test void overdueUsesServerFlagAndIsStillReturnable() {
        assertTrue(DeskReport.overdue(overdue));
        assertFalse(DeskReport.overdue(current));
        assertTrue(Action.RETURN_COPY.accepts(overdue));
        assertEquals(List.of(overdue), DeskReport.filter(Page.MY_LOANS, loans, null, "Overdue", ""));
        assertEquals(List.of(current), DeskReport.filter(Page.LOANS, loans, null, "All", "on_loan"));
    }

    @Test void loanHistoryUsesReaderIdNotAnEmailOrNameSubstring() {
        assertEquals(List.of(current,returned), DeskReport.filter(Page.LOANS, loans, loyal, "All", ""));
        assertEquals(List.of(returned), DeskReport.filter(Page.LOANS, loans, loyal, "All", "1984"));
        assertTrue(DeskReport.filter(Page.LOANS, loans, loyal, "Overdue", "").isEmpty());
    }

    @Test void onlyPendingAndOutstandingLoansPreventUnsubscribing() {
        assertEquals(Set.of(7,8,9), DeskReport.openBorrowers(loans));
        assertEquals(Set.of(), DeskReport.openBorrowers(List.of(returned, new Row(5,"DECLINED","T","",9))));
        assertEquals(Set.of(8), DeskReport.openBorrowers(List.of(returned,overdue)));
    }

    @Test void sameKeyInThreeAlertTypesOpensTheCorrectPage() {
        assertEquals(Page.FORMS, DeskReport.destination(new Row(1,"PROFILE","a","")));
        assertEquals(Page.COPIES, DeskReport.destination(new Row(1,"ARCHIVE","b","")));
        assertEquals(Page.LOANS, DeskReport.destination(new Row(1,"OVERDUE","c","")));
        assertThrows(IllegalArgumentException.class, () -> DeskReport.destination(returned));
    }

    @Test void searchDistinguishesActiveApplicationsAndInactiveReaders() {
        Row active = new Row(1,"ACTIVE","One","Submitted");
        Row rejected = new Row(2,"REJECTED","Active","Submitted");
        assertEquals(List.of(active), DeskReport.filter(Page.FORMS, List.of(active,rejected), null, "All", "active"));
        assertEquals(List.of(late), DeskReport.filter(Page.READERS, readers, null, "All", "inactive"));
    }

    @Test void writtenOffAndRoomOnlyCanBeSelectedByDisplayName() {
        Row room = new Row(1,"ROOM ONLY","A","Kafka");
        Row written = new Row(2,"WRITTEN_OFF","B","Kafka");
        assertEquals(List.of(room), DeskReport.filter(Page.COPIES, List.of(room,written),null,"Room only","kafka"));
        assertEquals(List.of(written), DeskReport.filter(Page.COPIES, List.of(room,written),null,"All","written off"));
    }

    @Test void exportUsesTheExactFilteredRecordsAndDoesNotIncludeInternalIds() throws Exception {
        var out = new StringWriter();
        ReportCsv.write(new Operator(11,"Op","op@example.org"), Page.RATINGS,
                DeskReport.filter(Page.RATINGS, readers, null, "Loyal", ""),out);
        assertTrue(out.toString().startsWith("\ufeff"));
        assertEquals(2, out.toString().lines().count());
        assertTrue(out.toString().contains("\"Subscribed\",\"Loyal\""));
        assertFalse(out.toString().contains("Non-loyal"));
        assertFalse(out.toString().contains("\"7\""));
    }

    @Test void exportQuotesUnicodeCommasAndFormulaText() throws Exception {
        var out = new StringWriter();
        ReportCsv.write(new Administrator(11,"Admin","a@example.org"), Page.COPIES,
                List.of(new Row(42,"AVAILABLE","  =1+1","Şerif, \"Книга\"\nNew")),out);
        assertTrue(out.toString().contains("\"'  =1+1\",\"Available\",\"Şerif, \"\"Книга\"\" New\"\r\n"));
        assertEquals(2, out.toString().lines().count());
    }

    @Test void readersCannotExportStaffReports() {
        var out = new StringWriter();
        assertThrows(SecurityException.class, () -> ReportCsv.write(
                new Reader(8,"Reader","r@example.org"),Page.READERS,readers,out));
        assertEquals("", out.toString());
    }

    @Test void overdueAsABookTitleDoesNotTriggerAnAlert() {
        Row title = new Row(33,"ON_LOAN","OVERDUE  /  INV-002","ROOM",1);
        assertFalse(DeskReport.overdue(title));
        assertEquals(title.title(),DeskReport.title(title));
        assertEquals("1984  /  INV-1",DeskReport.title(overdue));
    }

    @Test void summaryTextDoesNotRepeatTheRatingBadge() {
        assertEquals("Approved 03 Jan 2026  /  Loans 4", DeskReport.membershipDetail(loyal));
        assertEquals("Approved date unknown  /  Loans 0", DeskReport.membershipDetail(newReader));
    }
}
