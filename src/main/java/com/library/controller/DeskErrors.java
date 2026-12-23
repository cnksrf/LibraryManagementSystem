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
            case 1017, 28000, 28001 -> "Check the database account password and account status.";
            case 1031, 6550, 4063, 4068, 6575 -> "Check the Oracle setup with sql/verify.sql.";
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
