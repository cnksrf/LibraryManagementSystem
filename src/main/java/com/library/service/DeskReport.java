package com.library.service;

import com.library.model.Desk.Page;
import com.library.model.Desk.Row;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Interprets the five columns returned by the existing LIB_DESK_V1 cursors. */
public final class DeskReport {
    private DeskReport() {}

    private static final String LATE_PREFIX = "OVERDUE  /  ";
    private static final List<String> RATINGS = List.of("Loyal", "Non-loyal", "Unrated");

    public static List<String> options(Page page) {
        return switch (page) {
            case ALERTS -> List.of("Profile", "Overdue", "Archive");
            case FORMS -> List.of("Pending", "Active", "Rejected");
            case READERS -> List.of("Subscribed", "Inactive");
            case RATINGS -> RATINGS;
            case LOANS, MY_LOANS -> List.of("Requested", "On loan", "Overdue", "Returned", "Declined");
            case COPIES -> List.of("Available", "Room only", "Reserved", "Borrowed", "Written off");
        };
    }

    public static Set<Integer> openBorrowers(List<Row> loans) {
        return loans.stream().filter(r -> "REQUESTED".equals(r.state()) || "ON_LOAN".equals(r.state()))
                .map(Row::readerId).collect(Collectors.toUnmodifiableSet());
    }

    public static boolean overdue(Row row) {
        return row.state().equals("ON_LOAN") && row.title().startsWith(LATE_PREFIX)
                && row.title().indexOf("  /  ", LATE_PREFIX.length()) >= 0;
    }

    public static String title(Row row) {
        return overdue(row) ? row.title().substring(LATE_PREFIX.length()) : row.title();
    }

    public static String membershipDetail(Row reader) {
        int slash = reader.detail().lastIndexOf('/');
        return slash < 0 ? reader.detail() : reader.detail().substring(0, slash).stripTrailing();
    }

    public static String rating(Row reader) {
        int slash = reader.detail().lastIndexOf('/');
        String value = reader.detail().substring(slash + 1).strip();
        return RATINGS.stream().filter(r -> r.equalsIgnoreCase(value)).findFirst().orElse("Unrated");
    }

    public static String status(Page page, Row row) {
        if (page == Page.RATINGS) return rating(row);
        if (overdue(row)) return "Overdue";
        String raw = row.state().replace('_', ' ').toLowerCase(Locale.ROOT);
        return raw.isEmpty() ? raw : Character.toUpperCase(raw.charAt(0)) + raw.substring(1);
    }

    public static List<Row> filter(Page page, List<Row> rows, Row reader, String selected, String query) {
        String q = query.strip().toLowerCase(Locale.ROOT);
        String keyword = q.replace('_', ' ');
        boolean byRating = (page == Page.READERS || page == Page.RATINGS)
                && RATINGS.stream().anyMatch(r -> r.equalsIgnoreCase(keyword));
        boolean byState = options(page).stream().anyMatch(o -> o.equalsIgnoreCase(keyword));
        return rows.stream()
                .filter(row -> reader == null || reader.id() == row.readerId())
                .filter(row -> selected == null || "All".equals(selected) || selected.equals(status(page, row)))
                .filter(row -> {
                    if (q.isEmpty()) return true;
                    if (byRating) return rating(row).equalsIgnoreCase(keyword);
                    if (byState) return status(page, row).equalsIgnoreCase(keyword);
                    return (row.title() + " " + row.detail() + " " + row.state().replace('_', ' '))
                            .toLowerCase(Locale.ROOT).contains(q);
                }).toList();
    }

    public static String summary(Page page, List<Row> rows) {
        Map<String,Long> totals = rows.stream().map(r -> status(page,r))
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        return options(page).stream().filter(totals::containsKey)
                .map(state -> totals.get(state) + " " + state.toLowerCase(Locale.ROOT))
                .collect(Collectors.joining("     ·     "));
    }

    public static Page destination(Row alert) {
        return switch (alert.state()) {
            case "PROFILE" -> Page.FORMS;
            case "OVERDUE" -> Page.LOANS;
            case "ARCHIVE" -> Page.COPIES;
            default -> throw new IllegalArgumentException("Select a current alert.");
        };
    }
}
