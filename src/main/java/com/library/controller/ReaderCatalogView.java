package com.library.controller;

import com.library.command.CheckOverdueCommand;
import com.library.command.SearchBookCommand;
import com.library.model.BookCatalog;
import com.library.model.CatalogBook;
import com.library.model.Desk.Row;
import com.library.model.Reader;
import com.library.model.User;
import com.library.service.BookService;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

import static com.library.controller.LibraryPortal.label;

final class ReaderCatalogView {
    final Button leave;
    final Button room = new Button("Reading room");
    final Button takeout = new Button("Takeout");
    final Button loans = new Button("My loans");
    final ListView<CatalogBook> list = new ListView<>();
    final Button refresh = new Button("Refresh");
    final TextField search = new TextField();
    final Label message = label("", "notice");
    final VBox root;
    final Label reminder = label("", "reminder");

    ReaderCatalogView(BookService service, User user, BookCatalog catalog, String filter) {
        leave = new Button(user instanceof Reader ? "Sign out" : "Back to staff");
        HBox top = new HBox(18, label("Library", "small-wordmark"), space(),
                label(user.getName(), "identity"), leave);
        top.getStyleClass().add("top-bar");
        top.setAlignment(Pos.CENTER_LEFT);

        Label stats = label(catalog.books().size() + " titles    /    "
                + catalog.availableCopies() + " of " + catalog.totalCopies()
                + " copies available", "muted");
        HBox heading = new HBox(12, label("Catalog", "heading"), space(), stats);
        heading.setAlignment(Pos.CENTER_LEFT);


        list.setPlaceholder(label("No books found", "muted"));
        list.setCellFactory(ignored -> new BookCell());
        VBox.setVgrow(list, Priority.ALWAYS);
        search.setPromptText("Search by title, author or category");
        HBox.setHgrow(search, Priority.ALWAYS);
        refresh.getStyleClass().add("primary");
        HBox tools = new HBox(12, search, refresh);
        search.setText(filter);
        Runnable update = () -> {
            var searchBooks = new SearchBookCommand(service, catalog, search.getText());
            searchBooks.execute();
            List<CatalogBook> matches = searchBooks.getMatches();
            list.getItems().setAll(matches);
            message.setText(matches.size() == 1 ? "1 result" : matches.size() + " results");
        };
        search.textProperty().addListener((property, oldText, newText) -> update.run());
        update.run();

        VBox body = new VBox(12, heading, tools, DeskView.row(message, space(), reminder), list);
        message.setWrapText(true);
        reminder.setMinWidth(Region.USE_PREF_SIZE);
        if (user instanceof Reader) {
            takeout.getStyleClass().add("primary");
            room.setDisable(true);
            takeout.setDisable(true);
            list.getSelectionModel().selectedItemProperty().addListener((p, previous, current) -> {
                boolean unavailable = current == null || !current.isAvailable();
                takeout.setDisable(unavailable || current.takeoutCopies() == 0);
                room.setDisable(unavailable);
            });
            body.getChildren().add(DeskView.row(loans, space(), label("Request for", "muted"), room, takeout));
        }
        body.getStyleClass().add("catalog-body");
        VBox.setVgrow(body, Priority.ALWAYS);
        root = new VBox(top, body);
    }

    void updateLoans(List<Row> rows) {
        var check = new CheckOverdueCommand(rows);
        check.execute();
        int late = check.getOverdueLoans().size();
        long open = rows.stream().filter(r -> "ON_LOAN".equals(r.state()) || "REQUESTED".equals(r.state())).count();
        loans.setText(open == 0 ? "My loans" : "My loans (" + open + ")");
        reminder.setText(late == 0 ? "" : late + " overdue  ·  See My loans");
    }

    private static Region space() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    private static final class BookCell extends ListCell<CatalogBook> {
        private final Label title = label("", "book-title");
        private final Label details = label("", "muted");
        private final Label count = label("", "stock");
        private final HBox row;

        BookCell() {
            VBox description = new VBox(5, title, details);
            description.setMinWidth(0);
            HBox.setHgrow(description, Priority.ALWAYS);
            title.setWrapText(true);
            details.setWrapText(true);
            count.setMinWidth(Region.USE_PREF_SIZE);
            row = new HBox(15, description, count);
            row.setAlignment(Pos.CENTER_LEFT);
            row.prefWidthProperty().bind(widthProperty().subtract(36));
        }

        @Override
        protected void updateItem(CatalogBook book, boolean empty) {
            super.updateItem(book, empty);
            setText(null);
            if (empty || book == null) {
                setGraphic(null);
                return;
            }
            title.setText(book.title());
            String authors = book.authors().isEmpty() ? "Unknown author" : String.join(", ", book.authors());
            String categories = book.categories().isEmpty() ? "Uncategorized" : String.join(", ", book.categories());
            details.setText(authors + "    /    " + categories);
            count.setText(book.isAvailable() && book.takeoutCopies() == 0
                    ? book.availableCopies() + " room only"
                    : book.availableCopies() + " / " + book.totalCopies() + " available");
            if (book.takeoutCopies() > 0 && book.takeoutCopies() < book.availableCopies()) {
                count.setText(book.takeoutCopies() + " takeout  /  "
                        + (book.availableCopies() - book.takeoutCopies()) + " room only");
            }
            count.getStyleClass().remove("unavailable");
            if (!book.isAvailable()) count.getStyleClass().add("unavailable");
            setGraphic(row);
        }
    }
}
