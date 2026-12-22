package com.library.controller;

import com.library.model.BookCatalog;
import com.library.model.CatalogBook;
import com.library.model.Reader;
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
    final Button logout = new Button("Sign out");
    final Button refresh = new Button("Refresh");
    final TextField search = new TextField();
    final Label message = label("", "notice");
    final VBox root;

    ReaderCatalogView(BookService service, Reader reader, BookCatalog catalog, String filter) {
        HBox top = new HBox(18, label("Library", "small-wordmark"), space(),
                label(reader.getName(), "identity"), logout);
        top.getStyleClass().add("top-bar");
        top.setAlignment(Pos.CENTER_LEFT);

        Label stats = label(catalog.books().size() + " titles    /    "
                + catalog.availableCopies() + " of " + catalog.totalCopies()
                + " copies available", "muted");
        HBox heading = new HBox(12, label("Catalog", "heading"), space(), stats);
        heading.setAlignment(Pos.CENTER_LEFT);

        ListView<CatalogBook> list = new ListView<>();
        list.setPlaceholder(label("No books found", "muted"));
        list.setCellFactory(ignored -> new BookCell());
        VBox.setVgrow(list, Priority.ALWAYS);
        search.setPromptText("Search by title, author or category");
        HBox.setHgrow(search, Priority.ALWAYS);
        refresh.getStyleClass().add("primary");
        HBox tools = new HBox(12, search, refresh);
        search.setText(filter);
        Runnable update = () -> {
            List<CatalogBook> matches = service.searchCatalog(catalog, search.getText());
            list.getItems().setAll(matches);
            message.setText(matches.size() == 1 ? "1 result" : matches.size() + " results");
        };
        search.textProperty().addListener((property, oldText, newText) -> update.run());
        update.run();

        VBox body = new VBox(12, heading, tools, message, list);
        body.getStyleClass().add("catalog-body");
        VBox.setVgrow(body, Priority.ALWAYS);
        root = new VBox(top, body);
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
            count.setText(book.availableCopies() + " / " + book.totalCopies() + " available");
            count.getStyleClass().remove("unavailable");
            if (!book.isAvailable()) count.getStyleClass().add("unavailable");
            setGraphic(row);
        }
    }
}
