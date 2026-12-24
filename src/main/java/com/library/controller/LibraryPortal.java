package com.library.controller;

import com.library.command.*;
import com.library.database.DatabaseConnection;
import com.library.model.Administrator;
import com.library.model.BookCatalog;
import com.library.model.CatalogBook;
import com.library.model.Desk.*;
import com.library.model.Operator;
import com.library.model.Reader;
import com.library.model.User;
import com.library.repository.BookRepository;
import com.library.repository.DeskRepository;
import com.library.repository.OperatorRepository;
import com.library.repository.UserRepository;
import com.library.service.AuthenticationService;
import com.library.service.BookService;
import com.library.service.DeskReport;
import com.library.service.DeskService;
import com.library.service.OperatorService;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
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
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.nio.file.Files;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

// The local operator connects to XE once. Readers only use library credentials.
public final class LibraryPortal implements AutoCloseable {
    private final Stage stage;
    private final BookService books;
    private final CommandProcessor commands = new CommandProcessor();
    private Connection staff;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    // Only the single worker thread accesses the JDBC connection.
    private Connection connection;
    private boolean closed;
    private Timeline polling;
    private Administrator signedInAdmin;

    public LibraryPortal(Stage stage, BookService books) {
        this.stage = stage;
        this.books = books;
    }

    public void showConnection() {
        PasswordField secret = new PasswordField();
        secret.setPromptText("LIBRARY_APP password");
        Button connect = new Button("Connect to Oracle");
        Label message = label("", "notice");
        VBox form = form("Local setup", "Connect to the library",
                "Use local Oracle XE. For a new library, run Library.cmd setup first.",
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
        signedInAdmin = null;
        worker.execute(this::closeStaff);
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
                DeskView.row(label("Email", "field-label"), DeskView.space(), login.demoAccounts()), email,
                label("Password", "field-label"), password, signIn, message);
        Button reconnect = new Button("Reconnect to Oracle");
        reconnect.getStyleClass().add("link-button");
        reconnect.setOnAction(event -> showConnection());
        Button register = new Button("Apply for a reader profile");
        register.getStyleClass().add("link-button");
        register.setOnAction(e -> readerForm());
        form.getChildren().add(DeskView.row(register, DeskView.space(), reconnect));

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
                return commands.execute(new SignInCommand(auth, address, secret)).getUser();
            }, (Optional<User> result) -> {
                if (result.isEmpty()) {
                    message.setText("Invalid email or password.");
                    password.requestFocus();
                } else if (result.get() instanceof Reader reader) {
                    loadCatalog(reader, form, message, "", this::showLogin);
                } else {
                    signedInAdmin = result.get() instanceof Administrator admin ? admin : null;
                    unlockDesk(result.get());
                }
            });
        });
        showForm(form);
        email.requestFocus();
    }

    private void readerForm() {
        EntryForm view = new EntryForm(true);
        view.back.setOnAction(e -> showLogin());
        view.save.setOnAction(e -> {
            String first = view.first.getText(), last = view.last.getText(), email = view.email.getText();
            String pass = view.password.getText(), repeat = view.repeat.getText();
            view.password.clear();
            view.repeat.clear();
            run(view.root, view.message, "Submitting...", () -> {
                var command = new AddReaderCommand(desk(true), first, last, email, pass, repeat);
                return commands.execute(command).isSuccessful();
            }, done -> {
                view.save.setDisable(true);
                view.message.setText("Application received. Sign in after operator approval.");
            });
        });
        show(view.root);
    }

    private void unlockDesk(User user) {
        PasswordField input = new PasswordField();
        Button unlock = new Button("Open staff desk");
        Button logout = new Button("Sign out");
        Label message = label("", "notice");
        VBox panel = form("Staff access", "Welcome, " + user.getName(),
                "Use the staff database password for this session.",
                label("LIBRARY_STAFF password", "field-label"), input, unlock, message);
        panel.getChildren().add(logout);
        logout.setOnAction(e -> showLogin());
        unlock.setOnAction(e -> {
            String password = input.getText();
            input.clear();
            if (password.isEmpty()) { message.setText("Enter the staff password."); return; }
            run(panel, message, "Opening desk...", () -> {
                closeStaff();
                staff = DatabaseConnection.getConnection("LIBRARY_STAFF", password);
                return true;
            }, ok -> showDesk(user, Page.ALERTS, "", ""));
        });
        showForm(panel);
        input.requestFocus();
    }

    // Only called by the worker thread.
    private DeskService desk(boolean reader) {
        return new DeskService(new DeskRepository(reader ? connection : staff));
    }

    private void addBook(User user) {
        Scene previous = stage.getScene();
        EntryForm view = new EntryForm(false);
        view.back.setOnAction(e -> stage.setScene(previous));
        view.save.setOnAction(e -> {
            int year;
            try { year = Integer.parseInt(view.year.getText().strip()); }
            catch (NumberFormatException ex) { view.message.setText("Enter a numeric publication year."); return; }
            Edition book = new Edition(view.number.getText(), view.title.getText(), view.first.getText(),
                    view.last.getText(), view.genre.getText(), year);
            run(view.root, view.message, "Saving copy...", () -> {
                return commands.execute(new AddBookCommand(desk(false), user, book)).isSuccessful();
            }, done -> showDesk(user, Page.COPIES, book.inventory().strip(), "Copy saved."));
        });
        show(view.root);
    }

    private void showDesk(User user, Page page, String filter, String notice) {
        showDesk(user, page, filter, notice, null, 0);
    }

    private void showDesk(User user, Page page, String filter, String notice, Row reader, int focusId) {
        DeskView view = new DeskView(user, page, target -> showDesk(user, target, "", ""));
        view.onChange = (action, selected) -> updateRow(view, user, page, action, selected);
        view.reader = reader;
        view.search.setText(filter);
        view.leave.setOnAction(e -> {
            if (user instanceof Reader) {
                loadCatalog(user, view.root, view.message, "", this::showLogin);
            } else showLogin();
        });
        view.signOut.setOnAction(e -> showLogin());
        view.refresh.setOnAction(e -> loadPage(user, page, view, ""));
        view.catalog.setOnAction(e -> showStaffCatalog(user, view.message));
        view.add.setOnAction(e -> addBook(user));
        view.operator.setOnAction(e -> showOperatorRegistration());
        view.export.setOnAction(e -> export(user, page, view));
        view.open.setOnAction(e -> {
            Row alert = view.list.getSelectionModel().getSelectedItem();
            if (alert != null) {
                showDesk(user, DeskReport.destination(alert), "", "", null, alert.id());
            }
        });
        view.history.setOnAction(e -> {
            Row row = view.list.getSelectionModel().getSelectedItem();
            if (row != null) {
                showDesk(user, Page.LOANS, "", "", row, 0);
            }
        });
        show(view.root);
        loadPage(user, page, view, notice, focusId);
        observe(user, view.root, view::canRefresh, view::updateAlerts, view.message);
    }

    private void loadPage(User user, Page page, DeskView view, String notice) {
        loadPage(user, page, view, notice, 0);
    }

    private void loadPage(User user, Page page, DeskView view, String notice, int focusId) {
        run(view.root, view.message, "Refreshing...", () -> {
            var service = desk(user instanceof Reader);
            List<Row> rows = loadRows(service, user, page);
            Set<Integer> blocked = Set.of();
            if (page == Page.READERS && user instanceof Operator) {
                var loans = loadRows(service, user, Page.LOANS);
                blocked = commands.execute(new CheckSubscriptionCommand(loans)).getBlockedReaders();
            }
            return new Snapshot(rows, blocked);
        }, result -> {
            view.display(result.rows(), notice, result.openBorrowers());
            if (page == Page.ALERTS) view.alertCount(result.rows().size());
            if (focusId > 0) view.focusRecord(focusId);
            if (page != Page.ALERTS && page != Page.MY_LOANS) {
                checkAlerts(user, view.root, view::canRefresh, view::updateAlerts, view.message);
            }
        }, error -> view.display(List.of(), (notice + " " + DeskErrors.message(error)).strip()));
    }

    private record Snapshot(List<Row> rows, Set<Integer> openBorrowers) {}

    // Called by both the page refresh and the background notifications worker.
    private List<Row> loadRows(DeskService service, User user, Page page) throws SQLException {
        return switch (page) {
            case MY_LOANS, LOANS ->
                    commands.execute(new ShowBorrowRecordsCommand(service, user, page)).getLoans();
            case READERS ->
                    commands.execute(new ShowUsersCommand(service, user)).getReaders();
            case ALERTS, COPIES, FORMS, RATINGS ->
                    commands.execute(new ShowReportsCommand(service, user, page,
                            () -> new BookRepository(connection).copyDetails())).getRows();
        };
    }

    private void export(User user, Page page, DeskView view) {
        if (user instanceof Reader || view.list.getItems().isEmpty()) return;
        List<Row> snapshot = List.copyOf(view.list.getItems());
        FileChooser picker = new FileChooser();
        picker.setTitle("Export filtered report");
        picker.setInitialFileName("library-" + page.name().toLowerCase(Locale.ROOT) + ".csv");
        picker.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV file", "*.csv"));
        var file = picker.showSaveDialog(stage);
        if (file == null) return;
        run(view.root, view.message, "Exporting...", () -> {
            try (var out = Files.newBufferedWriter(file.toPath())) {
                commands.execute(new ExportReportCommand(user, page, snapshot, out));
            }
            return snapshot.size();
        }, size -> view.message.setText("Exported " + size + " records to " + file.getName()),
           error -> view.message.setText("Could not save this report. Choose a writable file and try again."));
    }

    // Only the visible screen polls, using the same serialized JDBC worker as all writes.
    private void observe(User user, Parent root, BooleanSupplier ready, Consumer<List<Row>> apply, Label message) {
        Timeline timer = new Timeline(new KeyFrame(Duration.seconds(30),
                e -> checkAlerts(user, root, ready, apply, message)));
        timer.setCycleCount(Timeline.INDEFINITE);
        root.getScene().windowProperty().addListener((p, previous, current) -> {
            if (current == null || closed) timer.stop();
            else { polling = timer; timer.playFromStart(); }
        });
        polling = timer;
        timer.play();
    }

    private boolean checkingAlerts;

    private void checkAlerts(User user, Parent root, BooleanSupplier ready, Consumer<List<Row>> apply, Label message) {
        if (closed || checkingAlerts || stage.getScene().getRoot() != root || !ready.getAsBoolean()) return;
        checkingAlerts = true;
        boolean mine = user instanceof Reader;
        Task<List<Row>> check = new Task<>() {
            @Override protected List<Row> call() throws SQLException {
                return loadRows(desk(mine), user, mine ? Page.MY_LOANS : Page.ALERTS);
            }
        };
        check.setOnSucceeded(e -> {
            checkingAlerts = false;
            if (!closed && stage.getScene().getRoot() == root && ready.getAsBoolean()) apply.accept(check.getValue());
        });
        check.setOnFailed(e -> {
            checkingAlerts = false;
            if (!closed && stage.getScene().getRoot() == root && ready.getAsBoolean()) {
                message.setText("Alerts could not refresh. " + DeskErrors.message(check.getException()));
            }
        });
        worker.execute(check);
    }

    private void updateRow(DeskView view, User user, Page page, Action action, Row selected) {
        if (stage.getScene().getRoot() != view.root) return;
        run(view.root, view.message, "Saving...", () -> {
            ChangeCommand command = DeskCommands.forAction(desk(false), user, page, action, selected);
            return commands.execute(command).isSuccessful();
        }, ok -> loadPage(user, page, view, "Saved. " + action.label + " / " + selected.title()),
           error -> {
               if (error instanceof SQLException sql && switch (sql.getErrorCode()) {
                   case 20505, 20506, 20510, 20511, 20512 -> true;
                   default -> false;
               }) loadPage(user, page, view, DeskErrors.message(error) + " List refreshed.");
               else view.message.setText(DeskErrors.message(error));
           });
    }

    private void request(Reader reader, ReaderCatalogView view, Action mode) {
        CatalogBook selected = view.list.getSelectionModel().getSelectedItem();
        if (selected == null || !selected.isAvailable()
                || (mode == Action.TAKEOUT && selected.takeoutCopies() == 0)) {
            view.message.setText("Select an available title.");
            return;
        }
        run(view.root, view.message, "Requesting...", () -> {
            var command = new BorrowBookCommand(desk(true), reader, mode, selected.bookId());
            return commands.execute(command).isSuccessful();
        }, ok -> {
            view.room.setDisable(true);
            view.takeout.setDisable(true);
            showDesk(reader, Page.MY_LOANS, "", "Request saved for " + selected.title()
                    + ". Awaiting operator approval.");
        }, error -> {
            if (error instanceof SQLException sql && sql.getErrorCode() == 20509) {
                loadCatalog(reader, view.root, view.message, view.search.getText(), this::showLogin,
                        "All eligible copies are taken. Availability has been refreshed.");
            } else view.message.setText(DeskErrors.message(error));
        });
    }

    private void closeStaff() {
        if (staff == null) return;
        try { staff.close(); }
        catch (SQLException error) { System.err.println("Staff close error " + error.getErrorCode()); }
        finally { staff = null; }
    }

    private void showOperatorRegistration() {
        Administrator admin = signedInAdmin;
        if (admin == null || closed) return;
        Scene previous = stage.getScene();
        OperatorForm view = new OperatorForm(admin);
        view.back.setOnAction(event -> {
            view.clearSecrets();
            stage.setScene(previous);
        });
        view.submit.setOnAction(event -> {
            if (signedInAdmin != admin || closed) return;
            String first = view.first.getText();
            String last = view.last.getText();
            String email = view.email.getText();
            String password = view.password.getText();
            String repeat = view.repeat.getText();
            String manager = view.manager.getText();
            view.clearSecrets();
            if (manager.isEmpty()) {
                view.message.setText("Enter the LIBRARY_OP_MGR password.");
                return;
            }
            if (manager.equals(password)) {
                view.message.setText("Choose an operator password different from the manager password.");
                return;
            }
            run(view.root, view.message, "Saving operator...", () -> {
                OperatorRepository repository = new OperatorRepository(
                        () -> DatabaseConnection.getConnection("LIBRARY_OP_MGR", manager));
                var command = new AddOperatorCommand(new OperatorService(repository),
                        admin, first, last, email, password, repeat);
                return commands.execute(command).getOperator();
            }, view::showCreated, view::showFailure);
        });
        show(view.root);
        view.first.requestFocus();
    }

    public void showStaffCatalog(User staff, Label message) {
        if (!(staff instanceof Administrator || staff instanceof Operator)) {
            message.setText("Staff access required.");
            return;
        }
        // Keep any work in progress in the existing staff form.
        Scene previous = stage.getScene();
        loadCatalog(staff, previous.getRoot(), message, "", () -> stage.setScene(previous));
    }

    private void loadCatalog(User user, Parent root, Label message, String filter, Runnable leave) {
        loadCatalog(user, root, message, filter, leave, "");
    }

    private void loadCatalog(User user, Parent root, Label message, String filter, Runnable leave, String notice) {
        run(root, message, "Loading books...",
                () -> commands.execute(new ShowBooksCommand(books, new BookRepository(connection))).getCatalog(),
                (BookCatalog catalog) -> {
                    ReaderCatalogView view = new ReaderCatalogView(books, user, catalog, filter);
                    view.leave.setOnAction(event -> leave.run());
                    if (user instanceof Reader reader) {
                        view.loans.setOnAction(e -> showDesk(reader, Page.MY_LOANS, "", ""));
                        view.room.setOnAction(e -> request(reader, view, Action.ROOM));
                        view.takeout.setOnAction(e -> request(reader, view, Action.TAKEOUT));
                    }
                    view.refresh.setOnAction(event ->
                            loadCatalog(user, view.root, view.message, view.search.getText(), leave));
                    show(view.root);
                    if (!notice.isEmpty()) view.message.setText(notice);
                    if (user instanceof Reader) {
                        BooleanSupplier ready = () -> !view.root.isDisabled();
                        observe(user, view.root, ready, view::updateLoans, view.message);
                        checkAlerts(user, view.root, ready, view::updateLoans, view.message);
                    }
                });
    }

    private <T> void run(Parent root, Label message, String progress,
                         Callable<T> work, Consumer<T> success) {
        run(root, message, progress, work, success, error -> message.setText(DeskErrors.message(error)));
    }

    private <T> void run(Parent root, Label message, String progress, Callable<T> work,
                         Consumer<T> success, Consumer<Throwable> failure) {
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
            failure.accept(task.getException());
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
        Scene scene = new Scene(root, 1050, 710);
        scene.getStylesheets().add(getClass().getResource("/library-portal.css").toExternalForm());
        stage.setTitle("Library Management System");
        stage.setMinWidth(920);
        stage.setMinHeight(620);
        stage.setScene(scene);
        stage.show();
    }

    private void closeConnection() throws SQLException {
        closeStaff();
        if (connection != null) {
            connection.close();
            connection = null;
        }
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        if (polling != null) polling.stop();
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
