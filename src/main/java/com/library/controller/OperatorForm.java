package com.library.controller;

import com.library.model.Administrator;
import com.library.model.Operator;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.sql.SQLException;

import static com.library.controller.LibraryPortal.label;

final class OperatorForm {
    final TextField first = new TextField();
    final TextField last = new TextField();
    final TextField email = new TextField();
    final PasswordField password = new PasswordField();
    final PasswordField repeat = new PasswordField();
    final PasswordField manager = new PasswordField();
    final Button submit = new Button("Create operator");
    final Button back = new Button("Back to staff");
    final Label message = label("", "notice");
    final VBox root;
    private final VBox body = new VBox(14);

    OperatorForm(Administrator admin) {
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox top = new HBox(16, label("Library", "small-wordmark"), gap,
                label(admin.getName(), "identity"), back);
        top.getStyleClass().add("top-bar");
        top.setAlignment(Pos.CENTER_LEFT);

        first.setPromptText("First name");
        last.setPromptText("Last name");
        email.setPromptText("Operator email");
        password.setPromptText("15 to 128 characters");
        repeat.setPromptText("Repeat operator password");
        manager.setPromptText("LIBRARY_OP_MGR password");
        HBox names = new HBox(16, field("First name", first), field("Last name", last));
        HBox secrets = new HBox(16, field("Operator password", password),
                field("Confirm password", repeat));
        Label hint = label("The new operator will sign in with this email. Oracle assigns the ID.", "muted");
        hint.setWrapText(true);
        VBox approval = new VBox(5, label("Administrator approval", "eyebrow"),
                label("Use the separate LIBRARY_OP_MGR database password.", "muted"), manager);
        approval.getStyleClass().add("approval");
        message.setWrapText(true);
        submit.getStyleClass().add("primary");
        submit.setDefaultButton(true);
        HBox actions = new HBox(14, submit, message);
        actions.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(message, Priority.ALWAYS);
        body.getChildren().addAll(java.util.List.of(
                new VBox(4, label("Add operator", "heading"), hint),
                names, field("Email address", email), secrets, approval, actions));
        body.setMaxWidth(780);
        body.getStyleClass().add("operator-body");
        VBox center = new VBox(body);
        center.setAlignment(Pos.CENTER);
        ScrollPane scroll = new ScrollPane(center);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("operator-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        root = new VBox(top, scroll);
    }

    private static VBox field(String title, TextField input) {
        input.setMaxWidth(Double.MAX_VALUE);
        VBox box = new VBox(4, label(title, "field-label"), input);
        box.setPrefWidth(300);
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    void clearSecrets() {
        password.clear();
        repeat.clear();
        manager.clear();
    }

    void showCreated(Operator operator) {
        submit.setDefaultButton(false);
        Label address = label(operator.getEmail(), "book-title");
        address.setWrapText(true);
        Label next = label("Return to staff and log out to try the new account.", "muted");
        next.setWrapText(true);
        body.getChildren().setAll(java.util.List.of(
                label("SAVED IN ORACLE", "eyebrow"),
                label("Operator created", "heading"),
                label(operator.getName(), "book-title"),
                address, label("User ID " + operator.getId() + "  /  Active", "stock"), next));
        back.requestFocus();
    }

    void showFailure(Throwable error) {
        String text = "Could not confirm the result. Check the account before retrying.";
        if (error instanceof IllegalArgumentException || error instanceof SecurityException) {
            text = error.getMessage();
        } else if (error instanceof SQLException sql) {
            text = switch (sql.getErrorCode()) {
                case 1017 -> "Check the LIBRARY_OP_MGR password and setup.";
                case 28000, 28001 -> "The manager account is locked or expired. Check its setup.";
                case 6550, 1031, 4063, 6575 -> "Check the operator access setup in Oracle.";
                case 20401 -> "Administrator access denied. Sign in again.";
                case 20402, 12899 -> "Check the email or shorten the first and last names.";
                case 20404 -> "An account already uses this email. Choose a different one.";
                case 54, 30006 -> "This account is busy. Please try again.";
                default -> "Oracle error " + sql.getErrorCode() + ". Check the account before retrying.";
            };
        }
        message.setText(text);
    }
}
