package com.library.model;

import java.util.Set;

public final class Desk {
    private Desk() {}

    public enum Page {
        ALERTS("Alerts"), FORMS("Forms"), READERS("Readers"), LOANS("Loans"),
        COPIES("Copies"), RATINGS("Ratings"), MY_LOANS("My loans");

        public final String label;
        Page(String label) { this.label = label; }
    }

    public record Row(int id, String state, String title, String detail, int readerId) {
        public Row(int id, String state, String title, String detail) {
            this(id, state, title, detail, 0);
        }
    }

    public enum Action {
        ACCEPT("Approve profile", Page.FORMS, "PENDING"),
        REJECT("Reject profile", Page.FORMS, "PENDING"),
        SUBSCRIBE("Subscribe", Page.READERS, "INACTIVE"),
        PAUSE("Unsubscribe", Page.READERS, "SUBSCRIBED"),
        ISSUE("Approve loan", Page.LOANS, "REQUESTED"),
        DECLINE("Decline", Page.LOANS, "REQUESTED"),
        RETURN_COPY("Return book", Page.LOANS, "ON_LOAN"),
        ARCHIVE_COPY("Archive", Page.COPIES, "AVAILABLE"),
        WRITE_OFF("Write off", Page.COPIES, "AVAILABLE", "ROOM ONLY"),
        TAKEOUT("Takeout", null), ROOM("Reading room", null);

        public final String label;
        public final Page page;
        private final Set<String> states;

        Action(String label, Page page, String... from) {
            this.label = label;
            this.page = page;
            states = Set.of(from);
        }
        public boolean accepts(Row row) {
            return row != null && states.contains(row.state());
        }
    }

    public record Edition(String inventory, String title, String first, String last, String genre, int year) {}
}
