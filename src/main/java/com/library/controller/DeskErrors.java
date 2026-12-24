package com.library.controller;

import java.sql.SQLException;

final class DeskErrors {
    private DeskErrors() {}

    static String message(Throwable error) {
        if (error instanceof IllegalArgumentException || error instanceof SecurityException) {
            return error.getMessage();
        }
        if (!(error instanceof SQLException sql)) return "Could not complete the request.";
        return switch (sql.getErrorCode()) {
            case 1 -> "A record already exists. Check the email, inventory number or archive status.";
            case 54, 30006, 60 -> "Someone else is updating this record. Refresh and retry.";
            case 1017 -> "Check the local Oracle password for this step. Use your library password only on the email screen.";
            case 28000, 28001 -> "This Oracle account is locked or expired. Check its status in Oracle XE.";
            case 12505, 12514, 12541, 17002 -> "Cannot reach local Oracle XE. Check the XE service and listener on port 1521.";
            case 1031, 6550, 4063, 4068, 6575 -> "Run Library.cmd check to verify the local Oracle installation.";
            case 12899, 20502, 20504 -> "Check field lengths, email and year.";
            case 20501 -> "Access denied. Check your account and sign in again.";
            case 20503 -> "An account or application already uses this email.";
            case 20506 -> "Resolve all pending requests and outstanding loans before unsubscribing.";
            case 20507 -> "An active subscription is required. Ask an operator to subscribe the reader.";
            case 20508 -> "You already have an open request or loan for this title.";
            case 20509 -> "No eligible copy. Try the reading room for archived books, or refresh.";
            case 20505, 20510, 20511, 20512 -> "The record has changed or is unavailable. Refresh the list.";
            default -> "Oracle error " + sql.getErrorCode() + ". Refresh or reconnect before retrying.";
        };
    }
}
