package com.library;

import com.library.controller.LibraryPortal;
import com.library.service.BookService;
import javafx.application.Application;
import javafx.stage.Stage;
import org.apache.logging.log4j.LogManager;

public final class Main extends Application {
    private LibraryPortal portal;

    @Override public void start(Stage stage) {
        LogManager.getLogger(Main.class).info("Library Management System started.");
        portal = new LibraryPortal(stage, new BookService());
        portal.showConnection();
    }

    @Override public void stop() {
        if (portal != null) portal.close();
    }

    public static void main(String[] args) { launch(args); }
}
