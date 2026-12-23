package com.library.service;

import com.library.model.Administrator;
import com.library.model.Operator;
import com.library.model.User;
import com.library.model.Desk.Page;
import com.library.model.Desk.Row;

import java.io.IOException;
import java.io.Writer;
import java.util.List;

public final class ReportCsv {
    private ReportCsv() {}

    public static void write(User actor, Page page, List<Row> rows, Writer out) throws IOException {
        if (!(actor instanceof Operator || actor instanceof Administrator) || page == Page.MY_LOANS) {
            throw new SecurityException("Staff report required.");
        }
        // Excel uses the BOM to identify UTF-8 when a CSV is opened directly.
        out.write('\ufeff');
        boolean readers = page == Page.READERS || page == Page.RATINGS;
        if (readers) {
            line(out, "Reader and email", "Subscription", "Rating", "Approval and borrowing history");
        } else {
            String primary = switch (page) {
                case FORMS -> "Applicant";
                case LOANS -> "Book and inventory number";
                case COPIES -> "Inventory number and book";
                default -> "Alert";
            };
            line(out, primary, "Status", "Details");
        }
        for (Row row : rows) {
            if (readers) {
                line(out, row.title(), DeskReport.status(Page.READERS, row), DeskReport.rating(row), DeskReport.membershipDetail(row));
            } else {
                line(out, DeskReport.title(row), DeskReport.status(page, row), row.detail());
            }
        }
    }

    private static void line(Writer out, String... values) throws IOException {
        for (int i = 0; i < values.length; i++) {
            if (i > 0) out.write(',');
            String cell = values[i].replace('\r', ' ').replace('\n', ' ').replace('\t', ' ');
            String trimmed = cell.stripLeading();
            // Quoting alone does not stop spreadsheets from evaluating formula text.
            if (!trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0) cell = "'" + cell;
            out.write('"' + cell.replace("\"", "\"\"") + '"');
        }
        out.write("\r\n");
    }
}
