package com.library.controller;

import com.library.model.DemoAccount;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

public class LoginView {

    private TextField emailField = new TextField();
    private PasswordField passwordField = new PasswordField();
    private Button loginButton = new Button("Login");

    // Creates the login interface.
    public VBox createView() {

        Label title = new Label("Library Management System");
        Label loginTitle = new Label("Login");

        emailField.setPromptText("Email");
        passwordField.setPromptText("Password");

        emailField.setMaxWidth(300);
        passwordField.setMaxWidth(300);
        loginButton.setPrefWidth(150);

        VBox layout = new VBox(15,
                title,
                loginTitle,
                emailField,
                passwordField,
                loginButton);

        layout.setAlignment(Pos.CENTER);
        layout.setPadding(new Insets(20));

        return layout;
    }

    // Shortcuts only fill the email. SignInCommand still validates the password and role in XE.
    MenuButton demoAccounts() {
        MenuButton menu = new MenuButton("Demo accounts");
        menu.getStyleClass().add("demo-accounts");
        for (DemoAccount account : DemoAccount.values()) {
            MenuItem item = new MenuItem(account.role() + "   /   " + account.email());
            item.setOnAction(event -> {
                passwordField.clear();
                emailField.setText(account.email());
                passwordField.requestFocus();
            });
            menu.getItems().add(item);
        }
        return menu;
    }

    public TextField getEmailField() {
        return emailField;
    }

    public PasswordField getPasswordField() {
        return passwordField;
    }

    public Button getLoginButton() {
        return loginButton;
    }
}