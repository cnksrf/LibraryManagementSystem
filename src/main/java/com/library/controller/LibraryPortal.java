package com.library.controller;

import com.library.database.DatabaseConnection;
import com.library.model.BookCatalog;
import com.library.model.Reader;
import com.library.model.User;
import com.library.repository.BookRepository;
import com.library.repository.UserRepository;
import com.library.service.AuthenticationService;
import com.library.service.BookService;
import javafx.concurrent.Task;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

// The local operator connects to XE once. Readers only use library credentials.
public final class LibraryPortal implements AutoCloseable {
    private final Stage stage;
    private final BookService books;
    private final Consumer<User> openStaffScreen;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    // Only the single worker thread accesses the JDBC connection.
    private Connection connection;
    private boolean closed;

    public LibraryPortal(Stage stage, BookService books, Consumer<User> openStaffScreen) {
        this.stage = stage;
        this.books = books;
        this.openStaffScreen = openStaffScreen;
    }

    public void showConnection() {
        PasswordField secret = new PasswordField();
        secret.setPromptText("LIBRARY_APP password");
        Button connect = new Button("Connect to Oracle");
        Label message = label("", "notice");
        VBox form = form("Local setup", "Connect to the library",
                "Open a connection to Oracle XE on this computer.",
                label("LIBRARY_APP password", "field-label"), secret, connect, message);

        connect.setOnAction(event -> {
            String password = secret.getText();
            secret.clear();
            if (password.isEmpty()) {
                message.setText("Enter the database password.");
                return;
            }
            run(form, message, "Connecting...", () -> {
                closeConnection();
                Class.forName("oracle.jdbc.OracleDriver");
                connection = DatabaseConnection.getConnection("LIBRARY_APP", password);
                return true;
            }, ignored -> showLogin());
        });
        showForm(form);
        secret.requestFocus();
    }

    public void showLogin() {
        LoginView login = new LoginView();
        TextField email = login.getEmailField();
        PasswordField password = login.getPasswordField();
        Button signIn = login.getLoginButton();
        email.setPromptText("Email address");
        password.setPromptText("Library password");
        signIn.setText("Sign in");
        Label message = label("", "notice");
        VBox form = form("Library account", "Welcome back",
                "Sign in with your library email and password.",
                label("Email", "field-label"), email,
                label("Password", "field-label"), password, signIn, message);
        Button reconnect = new Button("Reconnect to Oracle");
        reconnect.getStyleClass().add("link-button");
        reconnect.setOnAction(event -> showConnection());
        form.getChildren().add(reconnect);

        signIn.setOnAction(event -> {
            String address = email.getText().strip();
            String secret = password.getText();
            password.clear();
            if (address.isEmpty() || secret.isBlank()) {
                message.setText("Enter your email and password.");
                return;
            }
            run(form, message, "Signing in...", () -> {
                AuthenticationService auth = new AuthenticationService(new UserRepository(connection));
                return auth.login(address, secret);
            }, (Optional<User> result) -> {
                if (result.isEmpty()) {
                    message.setText("Invalid email or password.");
                    password.requestFocus();
                } else if (result.get() instanceof Reader reader) {
                    loadCatalog(reader, form, message, "");
                } else {
                    openStaffScreen.accept(result.get());
                }
            });
        });
        showForm(form);
        email.requestFocus();
    }

    private void loadCatalog(Reader reader, Parent root, Label message, String filter) {
        run(root, message, "Loading books...",
                () -> books.loadCatalog(new BookRepository(connection)),
                (BookCatalog catalog) -> {
                    ReaderCatalogView view = new ReaderCatalogView(books, reader, catalog, filter);
                    view.logout.setOnAction(event -> showLogin());
                    view.refresh.setOnAction(event ->
                            loadCatalog(reader, view.root, view.message, view.search.getText()));
                    show(view.root);
                });
    }

    private <T> void run(Parent root, Label message, String progress,
                         Callable<T> work, Consumer<T> success) {
        root.setDisable(true);
        message.setText(progress);
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return work.call();
            }
        };
        task.setOnSucceeded(event -> {
            if (closed) return;
            root.setDisable(false);
            message.setText("");
            success.accept(task.getValue());
        });
        task.setOnFailed(event -> {
            if (closed) return;
            root.setDisable(false);
            Throwable error = task.getException();
            if (error instanceof SQLException sql) {
                message.setText("Oracle error " + sql.getErrorCode() + ". Check the connection.");
            } else {
                message.setText("Unable to complete the request. Check the application setup.");
            }
        });
        worker.execute(task);
    }

    private VBox form(String section, String heading, String hint, Region... controls) {
        Label description = label(hint, "muted");
        description.setWrapText(true);
        VBox box = new VBox(10, label(section, "eyebrow"), label(heading, "heading"), description);
        box.setAlignment(Pos.CENTER_LEFT);
        box.getStyleClass().add("account-form");
        for (Region control : controls) {
            control.setMaxWidth(Double.MAX_VALUE);
            if (control instanceof Button button) {
                button.getStyleClass().add("primary");
                button.setDefaultButton(true);
            }
            if (control instanceof Label text) text.setWrapText(true);
            box.getChildren().add(control);
        }
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    private void showForm(VBox form) {
        HBox shelf = new HBox(6);
        shelf.setAlignment(Pos.BOTTOM_LEFT);
        shelf.getStyleClass().add("shelf");
        int[] heights = {85, 110, 97, 122, 76, 98};
        for (int i = 0; i < heights.length; i++) {
            Region spine = new Region();
            spine.setPrefSize(i == 3 ? 36 : 24, heights[i]);
            spine.setMaxHeight(heights[i]);
            spine.getStyleClass().add("spine-" + (i % 3));
            shelf.getChildren().add(spine);
        }
        VBox brand = new VBox(20, label("Library", "wordmark"), shelf,
                label("Library Management System", "caption"));
        brand.getStyleClass().add("brand");
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.setMinWidth(280);
        brand.setPrefWidth(340);
        show(new HBox(brand, form));
    }

    static Label label(String text, String style) {
        Label result = new Label(text);
        result.getStyleClass().add(style);
        return result;
    }

    private void show(Parent root) {
        Scene scene = new Scene(root, 920, 600);
        scene.getStylesheets().add(getClass().getResource("/library-portal.css").toExternalForm());
        stage.setTitle("Library Management System");
        stage.setMinWidth(800);
        stage.setMinHeight(560);
        stage.setScene(scene);
        stage.show();
    }

    private void closeConnection() throws SQLException {
        if (connection != null) {
            connection.close();
            connection = null;
        }
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        worker.execute(() -> {
            try {
                closeConnection();
            } catch (SQLException error) {
                System.err.println("Oracle close error " + error.getErrorCode());
            }
        });
        worker.shutdown();
    }
}
