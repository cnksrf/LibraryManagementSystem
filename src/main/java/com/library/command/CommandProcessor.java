package com.library.command;

import java.sql.SQLException;
import java.util.Objects;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Invokes a command on the caller's thread and returns it for its typed getters.
 * The portal calls this from its JDBC worker. No commands or passwords are retained.
 */
public final class CommandProcessor {
    private static final Logger LOG = LogManager.getLogger(CommandProcessor.class);

    public <C extends Command> C execute(C command) throws SQLException {
        Objects.requireNonNull(command);
        LOG.debug("Executing {}", command.getClass().getSimpleName());
        try {
            command.execute();
            return command;
        } catch (DatabaseFailure failure) {
            // Preserve the driver's error code and any rollback failures for the UI.
            throw (SQLException) failure.getCause();
        }
    }

    // The existing Command.execute() contract does not declare checked exceptions.
    @FunctionalInterface
    interface Operation extends Command {
        void run() throws SQLException;

        @Override default void execute() {
            try {
                run();
            } catch (SQLException failure) {
                throw new DatabaseFailure(failure);
            }
        }
    }

    private static final class DatabaseFailure extends RuntimeException {
        private static final long serialVersionUID = 1L;

        DatabaseFailure(SQLException cause) {
            super("Database operation failed", cause);
        }
    }
}
