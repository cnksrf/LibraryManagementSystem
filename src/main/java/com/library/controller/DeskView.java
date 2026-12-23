package com.library.controller;

import com.library.command.SearchUserCommand;
import com.library.model.Desk.*;
import com.library.model.Operator;
import com.library.model.User;
import com.library.service.DeskReport;

import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.library.controller.LibraryPortal.label;

final class DeskView {
    final VBox root;
    final Label message = label("", "notice");
    final TextField search = new TextField();
    final ComboBox<String> status = new ComboBox<>();
    final ListView<Row> list = new ListView<>();
    final Button leave = new Button("Sign out");
    final Button signOut = new Button("Sign out");
    final Button refresh = new Button("Refresh");
    final Button catalog = new Button("Catalog");
    final Button add = new Button("Add copy");
    final Button operator = new Button("Add Operator");
    final Button history = new Button("Loan history");
    final Button export = new Button("Export CSV");
    final Button open = new Button("Open record");
    private final Button alerts = new Button("Alerts");
    private final Label count = label("", "result-count");
    private final Label summary = label("", "muted");
    BiConsumer<Action,Row> onChange;
    Row reader;
    private final HBox actions = row();
    private final Page page;
    private List<Row> data = List.of();
    private boolean confirming;
    private Set<Integer> openBorrowers = Set.of();

    DeskView(User user, Page page, Consumer<Page> navigate) {
        this.page = page;
        boolean mine = page == Page.MY_LOANS;
        Label identity = label(user.getName() + "   ·   " + user.getRole(), "identity");
        identity.setMinWidth(0);
        HBox top = row(label("Library", "small-wordmark"), space(), identity);
        if (!mine) top.getChildren().add(catalog);
        top.getChildren().add(leave);
        top.getStyleClass().add("top-bar");
        HBox menu = row();
        menu.getStyleClass().add("desk-tabs");
        if (mine) {
            leave.setText("Back to catalog");
            top.getChildren().add(signOut);
        } else {
            for (Page target : Page.values()) {
                if (target == Page.MY_LOANS) continue;
                Button tab = target == Page.ALERTS ? alerts : new Button(target.label);
                if (target == page) tab.getStyleClass().add("primary");
                tab.setOnAction(e -> navigate.accept(target));
                menu.getChildren().add(tab);
            }
            menu.getChildren().add(space());
            menu.getChildren().add(user instanceof Operator ? add : operator);
        }
        search.setPromptText(switch (page) {
            case READERS, RATINGS -> "Search by reader name, email or rating";
            case COPIES -> "Search by inventory number, title, author or genre";
            case LOANS, MY_LOANS -> "Search by book, inventory number or borrowing mode";
            default -> "Search " + page.label.toLowerCase(Locale.ROOT);
        });
        HBox.setHgrow(search, Priority.ALWAYS);
        status.getItems().add("All");
        status.getItems().addAll(DeskReport.options(page));
        status.setValue("All");
        status.setAccessibleText(page == Page.RATINGS ? "Reader rating" : "Status");
        status.setPrefWidth(155);
        HBox head = row(label(page.label, "heading"), count, space());
        if (!mine) head.getChildren().add(export);
        head.getChildren().add(refresh);
        HBox filters = row(search, status);
        list.setCellFactory(view -> new Entry(page));
        list.setPlaceholder(label("No matching records", "muted"));
        VBox.setVgrow(list, Priority.ALWAYS);
        search.textProperty().addListener((p, old, text) -> filter());
        status.valueProperty().addListener((p, old, text) -> filter());
        if (user instanceof Operator) {
            for (Action op : Action.values()) {
                if (op.page != page) continue;
                Button btn = new Button(op.label);
                btn.setDisable(true);
                list.getSelectionModel().selectedItemProperty().addListener(
                        (p, old, selected) -> {
                            boolean blocked = op == Action.PAUSE && selected != null
                                    && openBorrowers.contains(selected.id());
                            btn.setDisable(!op.accepts(selected) || blocked);
                            if (op == Action.PAUSE && selected != null) {
                                message.setText(blocked
                                        ? "Open Loan history to resolve requests and outstanding loans before unsubscribing."
                                        : "Unsubscribing stops new requests. The reader can still sign in.");
                            }
                        });
                btn.setOnAction(e -> {
                    Row selected = list.getSelectionModel().getSelectedItem();
                    if (op.accepts(selected) && confirm(op, selected)) onChange.accept(op, selected);
                });
                actions.getChildren().add(btn);
            }
        }
        if (page == Page.READERS || page == Page.RATINGS) {
            history.disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());
            actions.getChildren().add(history);
        } else if (page == Page.ALERTS) {
            open.disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());
            open.getStyleClass().add("primary");
            actions.getChildren().add(open);
        }
        message.setWrapText(true);
        summary.setWrapText(true);
        VBox body = new VBox(10);
        if (!mine) body.getChildren().add(menu);
        body.getChildren().addAll(List.of(head, filters, summary, list, message));
        if (!actions.getChildren().isEmpty()) body.getChildren().add(actions);
        body.getStyleClass().add("catalog-body");
        VBox.setVgrow(body, Priority.ALWAYS);
        root = new VBox(top, body);
        filter();
    }

    void alertCount(int size) {
        alerts.setText(size == 0 ? "Alerts" : "Alerts (" + size + ")");
    }

    boolean canRefresh() {
        return !root.isDisabled() && !confirming && !status.isShowing();
    }

    void display(List<Row> rows, String notice, Set<Integer> borrowers) {
        openBorrowers = borrowers;
        display(rows, notice);
    }

    void display(List<Row> rows, String notice) {
        data = rows;
        filter();
        if (!notice.isBlank()) message.setText(notice);
    }

    void updateAlerts(List<Row> rows) {
        alertCount(rows.size());
        if ((page != Page.ALERTS && page != Page.MY_LOANS) || data.equals(rows)) return;
        Row selected = list.getSelectionModel().getSelectedItem();
        display(rows, "");
        if (selected != null && list.getItems().contains(selected)) list.getSelectionModel().select(selected);
    }

    void focusRecord(int id) {
        for (Row row : list.getItems()) {
            if (row.id() == id) {
                list.getSelectionModel().select(row);
                list.scrollTo(row);
                return;
            }
        }
        message.setText("This record is no longer available. Refresh the alerts.");
    }

    private void filter() {
        list.getSelectionModel().clearSelection();
        List<Row> result;
        if (page == Page.READERS || page == Page.RATINGS || page == Page.FORMS) {
            var searchUsers = new SearchUserCommand(page, data, status.getValue(), search.getText());
            searchUsers.execute();
            result = searchUsers.getMatches();
        } else {
            result = DeskReport.filter(page, data, reader, status.getValue(), search.getText());
        }
        list.getItems().setAll(result);
        count.setText(String.valueOf(result.size()));
        export.setDisable(result.isEmpty());
        String totals = DeskReport.summary(page, result);
        summary.setText(totals.isEmpty() ? "No matching records" : totals);
        String hint = switch (page) {
            case MY_LOANS -> "Requests require operator approval. Loans run for 30 days from approval.";
            case ALERTS -> "Select an alert to open its form, overdue loan or copy. Checks every 30 seconds.";
            case READERS -> "Unsubscribing stops new requests. Resolve pending requests and loans first.";
            case RATINGS -> "Late or overdue loans count as non-loyal. Readers with no returns or delays are unrated.";
            case FORMS -> "Approving a profile also activates the reader’s subscription.";
            case COPIES -> "Archived copies can only be used in the reading room.";
            case LOANS -> "A loan is overdue when its return deadline has passed.";
        };
        if (reader != null) hint = reader.title() + "   /   Click Loans for all readers.";
        message.setText(hint);
    }

    private boolean confirm(Action action, Row selected) {
        Alert dialog = new Alert(Alert.AlertType.CONFIRMATION);
        dialog.initOwner(root.getScene().getWindow());
        dialog.setTitle(action.label);
        dialog.setHeaderText(action.label + "  /  " + selected.title());
        dialog.setContentText(selected.detail() + switch (action) {
            case WRITE_OFF -> "\nThis damaged copy will permanently leave circulation.";
            case PAUSE -> "\nThis stops new borrowing requests. The reader can still sign in.";
            case ARCHIVE_COPY -> "\nThis copy will be restricted to the reading room.";
            default -> "";
        });
        confirming = true;
        try { return dialog.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK; }
        finally { confirming = false; }
    }

    static HBox row(javafx.scene.Node... nodes) {
        HBox box = new HBox(10, nodes);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    static Region space() {
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        return gap;
    }

    private static final class Entry extends ListCell<Row> {
        private final Label title = label("", "book-title");
        private final Label detail = label("", "muted");
        private final Label state = label("", "stock");
        private final VBox text = new VBox(5, title, detail);
        private final HBox line = row(text, state);
        private final Page page;

        Entry(Page page) {
            this.page = page;
            title.setWrapText(true);
            detail.setWrapText(true);
            text.setMinWidth(0);
            HBox.setHgrow(text, Priority.ALWAYS);
            state.setMinWidth(Region.USE_PREF_SIZE);
            line.prefWidthProperty().bind(widthProperty().subtract(36));
        }

        @Override protected void updateItem(Row r, boolean empty) {
            super.updateItem(r, empty);
            setText(null);
            if (empty || r == null) { setGraphic(null); return; }
            title.setText(DeskReport.title(r));
            detail.setText(page == Page.RATINGS ? DeskReport.status(Page.READERS, r) + "  /  "
                    + DeskReport.membershipDetail(r) : r.detail());
            String value = DeskReport.status(page, r);
            state.setText(value.toUpperCase(Locale.ROOT));
            state.getStyleClass().removeAll("unavailable", "neutral");
            switch (value) {
                case "Overdue", "Written off", "Non-loyal", "Rejected", "Declined" -> state.getStyleClass().add("unavailable");
                case "Inactive", "Unrated", "Returned", "Archive" -> state.getStyleClass().add("neutral");
                default -> { }
            }
            setGraphic(line);
        }
    }
}
