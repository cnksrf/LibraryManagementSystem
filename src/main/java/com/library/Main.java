
package com.library;

import com.library.model.Book;
import com.library.service.BookService;
import com.library.model.User;
import com.library.service.UserService;
import com.library.model.Reader;
import com.library.model.BorrowRecord;
import javafx.scene.control.ScrollPane;
import com.library.controller.LoginView;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

// Creates the JavaFX interface and connects user actions to BookService.
public class Main extends Application {

    private BookService bookService = new BookService();

    // Manages library readers and operators.
    private UserService userService = new UserService();


    // Stores the currently logged-in user.
    private User currentUser;


    @Override
    public void start(Stage stage) {

        userService.addAdministrator(900, "Admin", "admin@example.com");
        userService.addOperator(901, "Operator", "operator@example.com");
        userService.addReader(902, "Reader", "reader@example.com");

        showLoginScreen(stage);
    }

    private void showLoginScreen(Stage stage) {

        LoginView loginView = new LoginView();

        Scene loginScene = new Scene(
                loginView.createView(), 500, 400);

        stage.setTitle("Library Management System");

        loginScene.getStylesheets().add(
                getClass().getResource("/style.css").toExternalForm()
        );


        stage.setScene(loginScene);
        stage.show();

        // Temporary login for testing.
        loginView.getLoginButton().setOnAction(e -> {

            String email = loginView.getEmailField().getText();
            String password = loginView.getPasswordField().getText();

            User user = userService.findUserByEmail(email);

            if (user != null && password.equals("1234")) {

                currentUser = user;

                showMessage("Welcome " + user.getName()
                        + " - " + user.getRole());

                showMainScreen(stage);

            } else {
                showMessage("Invalid email or password!");
            }
        });
    }



    public void showMainScreen(Stage stage) {



        // Displays the current user.
        Label currentUserLabel = new Label(
                "Logged in as: " + currentUser.getName()
                        + " - " + currentUser.getRole());

        Button logoutButton = new Button("Logout");

// Returns to the login screen.
        logoutButton.setOnAction(e -> {
            currentUser = null;
            showLoginScreen(stage);
        });

        HBox accountBar = new HBox(20,
                currentUserLabel, logoutButton);



        // Create the input fields for book information.
        Label title = new Label("Library Management System");

        TextField idField = new TextField();
        idField.setPromptText("Book ID");

        TextField nameField = new TextField();
        nameField.setPromptText("Book Title");

        TextField authorField = new TextField();
        authorField.setPromptText("Author");

        TextField categoryField = new TextField();
        categoryField.setPromptText("Category");

        // Input fields for user information.
        TextField userIdField = new TextField();
        userIdField.setPromptText("User ID");

        TextField userNameField = new TextField();
        userNameField.setPromptText("Full Name");

        TextField userEmailField = new TextField();
        userEmailField.setPromptText("Email");


        // Buttons for user management.
        Button addReaderButton = new Button("Add Reader");
        Button addOperatorButton = new Button("Add Operator");
        Button searchUserButton = new Button("Search User");
        Button showUsersButton = new Button("Show Users");
        Button removeUserButton = new Button("Remove User");


        // Subscription management buttons.
        Button subscribeButton = new Button("Subscribe");
        Button unsubscribeButton = new Button("Unsubscribe");
        Button checkSubscriptionButton = new Button("Check Subscription");


        // Buttons for the main library operations.
        Button addButton = new Button("Add Book");
        Button removeButton = new Button("Remove Book");
        Button searchButton = new Button("Search Book");
        Button borrowButton = new Button("Borrow Book");
        Button returnButton = new Button("Return Book");
        Button showButton = new Button("Show All");

        ListView<String> bookList = new ListView<>();

        // Add a new book after checking the entered information.
        addButton.setOnAction(e -> {

            try {
                int id = Integer.parseInt(idField.getText().trim());
                String name = nameField.getText().trim();
                String author = authorField.getText().trim();
                String category = categoryField.getText().trim();

                if (id <= 0 || name.isEmpty() ||
                        author.isEmpty() || category.isEmpty()) {
                    showMessage("Please enter valid book information.");
                    return;
                }

                Book book = new Book(id, name, author, category);

                if (bookService.addBook(book)) {
                    updateList(bookList);
                    showMessage("Book added successfully!");

                    idField.clear();
                    nameField.clear();
                    authorField.clear();
                    categoryField.clear();

                } else {
                    showMessage("Book ID already exists!");
                }

            } catch (NumberFormatException ex) {
                showMessage("Please enter a valid Book ID!");
            }
        });

        // Remove a book using its ID if it is not borrowed.
        removeButton.setOnAction(e -> {

            try {
                int id = Integer.parseInt(idField.getText().trim());

                if (bookService.removeBook(id)) {
                    updateList(bookList);
                    showMessage("Book removed!");
                } else {
                    showMessage("Book not found or currently borrowed!");
                }

            } catch (NumberFormatException ex) {
                showMessage("Enter a valid Book ID!");
            }
        });

        // Search for a book and display its information.
        searchButton.setOnAction(e -> {

            try {
                int id = Integer.parseInt(idField.getText().trim());
                Book book = bookService.searchBook(id);

                bookList.getItems().clear();

                if (book != null) {
                    bookList.getItems().add(bookInfo(book));
                } else {
                    showMessage("Book not found!");
                }

            } catch (NumberFormatException ex) {
                showMessage("Enter a valid Book ID!");
            }
        });

        // Directs the user to the borrowing records section.
        borrowButton.setOnAction(e -> {
            showMessage("Please use Borrow for User in Borrow Records.");
        });


        // Directs the user to the return records section.
        returnButton.setOnAction(e -> {
            showMessage("Please use Return Book in Borrow Records.");
        });

        // Display all books in the library.
        showButton.setOnAction(e -> {
            updateList(bookList);
        });

        // Arrange the buttons and input fields in the window.
        HBox buttons1 = new HBox(10,
                addButton, removeButton, searchButton);

        HBox buttons2 = new HBox(10,
                borrowButton, returnButton, showButton);


        // User management buttons.
        HBox userButtons1 = new HBox(10,
                addReaderButton, addOperatorButton, searchUserButton);

        HBox userButtons2 = new HBox(10,
                showUsersButton, removeUserButton);


        // Subscription buttons layout.
        HBox subscriptionButtons = new HBox(10,
                subscribeButton,
                unsubscribeButton,
                checkSubscriptionButton);

        // Displays registered library users.
        Label userTitle = new Label("User Management");

        ListView<String> userList = new ListView<>();
        userList.setPrefHeight(150);


        // Adds a new reader.
        addReaderButton.setOnAction(e -> {
            try {
                int id = Integer.parseInt(userIdField.getText());

                boolean added = userService.addReader(
                        id,
                        userNameField.getText(),
                        userEmailField.getText()
                );

                if (added) {
                    showMessage("Reader added successfully!");
                    updateUserList(userList);
                } else {
                    showMessage("Invalid information or duplicate ID!");
                }

            } catch (NumberFormatException ex) {
                showMessage("Please enter a valid User ID!");
            }
        });




        // Adds a new operator.
        addOperatorButton.setOnAction(e -> {
            try {
                int id = Integer.parseInt(userIdField.getText());

                boolean added = userService.addOperator(
                        id,
                        userNameField.getText(),
                        userEmailField.getText()
                );

                if (added) {
                    showMessage("Operator added successfully!");
                    updateUserList(userList);
                } else {
                    showMessage("Invalid information or duplicate ID!");
                }

            } catch (NumberFormatException ex) {
                showMessage("Please enter a valid User ID!");
            }
        });



        // Searches for a user by ID.
        searchUserButton.setOnAction(e -> {
            try {
                int id = Integer.parseInt(userIdField.getText());

                User user = userService.findUser(id);

                userList.getItems().clear();

                if (user != null) {
                    userList.getItems().add(user.toString());
                } else {
                    showMessage("User not found!");
                }

            } catch (NumberFormatException ex) {
                showMessage("Please enter a valid User ID!");
            }
        });



        // Displays all registered users.
        showUsersButton.setOnAction(e -> {
            updateUserList(userList);
        });



        // Removes a user by ID.
        removeUserButton.setOnAction(e -> {
            try {
                int id = Integer.parseInt(userIdField.getText());

                boolean removed = userService.removeUser(id);

                if (removed) {
                    showMessage("User removed successfully!");
                    updateUserList(userList);
                } else {
                    showMessage("User not found!");
                }

            } catch (NumberFormatException ex) {
                showMessage("Please enter a valid User ID!");
            }
        });



        // Subscribe a reader.
        subscribeButton.setOnAction(e -> {
            try {
                int id = Integer.parseInt(userIdField.getText());

                boolean updated = userService.updateSubscription(id, true);

                if (updated) {
                    showMessage("Reader subscribed successfully!");
                    updateUserList(userList);
                } else {
                    showMessage("Reader not found!");
                }

            } catch (NumberFormatException ex) {
                showMessage("Please enter a valid User ID!");
            }
        });


        // Unsubscribe a reader.
        unsubscribeButton.setOnAction(e -> {
            try {
                int id = Integer.parseInt(userIdField.getText());

                boolean updated = userService.updateSubscription(id, false);

                if (updated) {
                    showMessage("Reader unsubscribed successfully!");
                    updateUserList(userList);
                } else {
                    showMessage("Reader not found!");
                }

            } catch (NumberFormatException ex) {
                showMessage("Please enter a valid User ID!");
            }
        });


        // Check reader subscription.
        checkSubscriptionButton.setOnAction(e -> {
            try {
                int id = Integer.parseInt(userIdField.getText());

                User user = userService.findUser(id);

                if (user instanceof Reader) {
                    Reader reader = (Reader) user;

                    if (reader.isSubscribed()) {
                        showMessage("Subscription is ACTIVE!");
                    } else {
                        showMessage("Subscription is INACTIVE!");
                    }

                } else {
                    showMessage("Reader not found!");
                }

            } catch (NumberFormatException ex) {
                showMessage("Please enter a valid User ID!");
            }
        });


        // Borrow records interface.
        Label borrowTitle = new Label("Borrow Records");

        TextField borrowBookIdField = new TextField();
        borrowBookIdField.setPromptText("Book ID");

        TextField borrowUserIdField = new TextField();
        borrowUserIdField.setPromptText("User ID");

        Button borrowForUserButton = new Button("Borrow for User");
        Button returnForUserButton = new Button("Return Book");
        Button showRecordsButton = new Button("Show Borrow Records");

        HBox borrowButtons = new HBox(10,
                borrowForUserButton,
                returnForUserButton,
                showRecordsButton);

        ListView<String> borrowRecordsList = new ListView<>();
        borrowRecordsList.setPrefHeight(150);




// Borrow a book for a user.
        borrowForUserButton.setOnAction(e -> {

            if (currentUser instanceof Reader) {
                showMessage("Access denied!");
                return;
            }
            try {

                int bookId = Integer.parseInt(borrowBookIdField.getText());
                int userId = Integer.parseInt(borrowUserIdField.getText());

                User user = userService.findUser(userId);

                if (!(user instanceof Reader)) {
                    showMessage("Reader not found!");
                    return;
                }

                // Check the reader's subscription.
                Reader reader = (Reader) user;

                if (!reader.isSubscribed()) {
                    showMessage("Reader subscription is inactive!");
                    return;
                }


                boolean borrowed = bookService.borrowBookForUser(bookId, userId);

                if (borrowed) {
                    showMessage("Book borrowed successfully!");
                    updateBorrowRecordsList(borrowRecordsList);
                    updateList(bookList);
                } else {
                    showMessage("Book not found or already borrowed!");
                }

            } catch (NumberFormatException ex) {
                showMessage("Please enter valid Book ID and User ID!");
            }
        });



        // Return a borrowed book.
        returnForUserButton.setOnAction(e -> {
            try {
                int bookId = Integer.parseInt(borrowBookIdField.getText());

                boolean returned = bookService.returnBookForUser(bookId);

                if (returned) {
                    showMessage("Book returned successfully!");
                    updateBorrowRecordsList(borrowRecordsList);
                    updateList(bookList);
                } else {
                    showMessage("Borrowed book record not found!");
                }

            } catch (NumberFormatException ex) {
                showMessage("Please enter a valid Book ID!");
            }
        });


        // Show all borrowing records.
        showRecordsButton.setOnAction(e -> {
            updateBorrowRecordsList(borrowRecordsList);
        });


        // Checks the permissions of the current user.
        boolean isAdmin = currentUser.getRole().equals("Administrator");
        boolean isOperator = currentUser.getRole().equals("Operator");
        boolean isReader = currentUser.getRole().equals("Reader");

// Book management permissions.
        addButton.setDisable(isReader);
        removeButton.setDisable(isReader);

// User management permissions.
        addReaderButton.setDisable(isReader);
        addOperatorButton.setDisable(!isAdmin);
        removeUserButton.setDisable(!isAdmin);
        searchUserButton.setDisable(isReader);
        showUsersButton.setDisable(isReader);

// Subscription permissions.
        subscribeButton.setDisable(isReader);
        unsubscribeButton.setDisable(isReader);
        checkSubscriptionButton.setDisable(isReader);

// Temporarily restrict borrowing to staff.
        borrowForUserButton.setDisable(isReader);


        Label reportsTitle = new Label("Library Reports");

        Button showReportsButton = new Button("Show Reports");

        TextArea reportsArea = new TextArea();
        reportsArea.setEditable(false);
        reportsArea.setPrefHeight(150);

        showReportsButton.setOnAction(e -> {
            reportsArea.setText(
                    "Total Books: " + bookService.getTotalBooks()
                            + "\nBorrowed Books: " + bookService.getBorrowedBooksCount()
                            + "\nAvailable Books: " + bookService.getAvailableBooksCount()
                            + "\nTotal Users: " + userService.getTotalUsers()
                            + "\nActive Subscriptions: "
                            + userService.getActiveSubscriptionsCount()
            );
        });


        Label notificationsTitle = new Label("Notifications");

        Button checkOverdueButton = new Button("Check Overdue Books");

        ListView<String> notificationsList = new ListView<>();
        notificationsList.setPrefHeight(150);

        checkOverdueButton.setOnAction(e -> {

            notificationsList.getItems().clear();

            for (BorrowRecord record : bookService.getOverdueRecords()) {
                notificationsList.getItems().add(record.toString());
            }

            if (notificationsList.getItems().isEmpty()) {
                notificationsList.getItems().add("No overdue books!");
            }
        });

        boolean canViewNotifications =
                !(currentUser instanceof Reader);

        checkOverdueButton.setDisable(!canViewNotifications);


        VBox root = new VBox(10,
                accountBar,
                title,
                idField,
                nameField,
                authorField,
                categoryField,
                buttons1,
                buttons2,
                bookList,

                userTitle,
                userIdField,
                userNameField,
                userEmailField,
                userButtons1,
                userButtons2,
                subscriptionButtons,
                userList,
                borrowTitle,
                borrowBookIdField,
                borrowUserIdField,
                borrowButtons,
                borrowRecordsList,
                reportsTitle,
                showReportsButton,
                reportsArea,
                notificationsTitle,
                checkOverdueButton,
                notificationsList
        );

        root.setStyle("-fx-padding: 20;");

        // Makes the window scrollable.
        ScrollPane scrollPane = new ScrollPane(root);
        scrollPane.setFitToWidth(true);

        Scene scene = new Scene(scrollPane, 900, 850);

        stage.setTitle("Library Management System");

        scene.getStylesheets().add(
                getClass().getResource("/style.css").toExternalForm()
        );


        stage.setScene(scene);
        stage.show();
    }

    // Converts book information into a readable format for the list.
    private String bookInfo(Book book) {

        String status;

        if (book.isBorrowed()) {
            status = "Borrowed";
        } else {
            status = "Available";
        }

        return book.getId() + " - " +
                book.getTitle() + " - " +
                book.getAuthor() + " - " +
                book.getCategory() + " - " + status;
    }

    // Refreshes the displayed book list after an operation.
    private void updateList(ListView<String> bookList) {

        bookList.getItems().clear();

        for (Book book : bookService.getBooks()) {
            bookList.getItems().add(bookInfo(book));
        }
    }


    // Refreshes the user list.
    private void updateUserList(ListView<String> userList) {

        userList.getItems().clear();

        for (User user : userService.getUsers()) {
            userList.getItems().add(user.toString());
        }
    }


    // Updates the borrowing records list.
    private void updateBorrowRecordsList(ListView<String> borrowRecordsList) {

        borrowRecordsList.getItems().clear();

        for (BorrowRecord record : bookService.getBorrowRecords()) {
            borrowRecordsList.getItems().add(record.toString());
        }
    }


    // Shows a message about the result of an operation.
    private void showMessage(String message) {

        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setContentText(message);
        alert.showAndWait();
    }

    // Starts the JavaFX application.
    public static void main(String[] args) {
        launch(args);
    }
}
