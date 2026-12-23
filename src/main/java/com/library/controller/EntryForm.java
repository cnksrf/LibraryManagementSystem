package com.library.controller;

import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import static com.library.controller.LibraryPortal.label;

final class EntryForm {
    final TextField first = new TextField(), last = new TextField(), email = new TextField();
    final PasswordField password = new PasswordField(), repeat = new PasswordField();
    final TextField title = new TextField(), genre = new TextField(), year = new TextField(), number = new TextField();
    final Button save;
    final Button back = new Button("Back");
    final Label message = label("", "notice");
    final VBox root;

    EntryForm(boolean reader) {
        HBox top = DeskView.row(label("Library", "small-wordmark"), DeskView.space(), back);
        top.getStyleClass().add("top-bar");
        VBox panel = new VBox(12, label(reader ? "Reader application" : "Add a book copy", "heading"));
        panel.setMaxWidth(740);
        panel.getStyleClass().add("operator-body");
        save = new Button(reader ? "Submit application" : "Save copy");
        save.getStyleClass().add("primary");
        save.setDefaultButton(true);
        if (reader) {
            panel.getChildren().add(label("An operator will review your profile before your first sign-in.", "muted"));
            panel.getChildren().add(DeskView.row(input("First name",first), input("Last name", last)));
            panel.getChildren().add(input("Email",email));
            password.setPromptText("15 to 128 characters");
            panel.getChildren().add(DeskView.row(input("Password",password), input("Confirm password",repeat)));
        } else {
            panel.getChildren().add(DeskView.row(input("Inventory number",number), input("Publication year",year)));
            panel.getChildren().add(input("Book title",title));
            panel.getChildren().add(DeskView.row(input("Author first name",first), input("Author last name",last)));
            panel.getChildren().add(input("Genre",genre));
        }
        message.setWrapText(true);
        panel.getChildren().add(save);
        panel.getChildren().add(message);
        VBox center = new VBox(panel);
        center.setAlignment(Pos.CENTER);
        ScrollPane scroll = new ScrollPane(center);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("operator-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        root = new VBox(top, scroll);
    }

    private VBox input(String name, TextField field) {
        field.setMaxWidth(Double.MAX_VALUE);
        VBox part = new VBox(4, label(name,"field-label"),field);
        part.setPrefWidth(300);
        HBox.setHgrow(part, Priority.ALWAYS);
        return part;
    }
}
