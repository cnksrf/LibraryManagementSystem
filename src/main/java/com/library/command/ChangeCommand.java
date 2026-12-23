package com.library.command;

/** Share the success flag between in-memory commands and transactional service calls. */
public abstract class ChangeCommand implements Command {
    private final CommandProcessor.Operation operation;
    private boolean successful;

    protected ChangeCommand(java.util.function.BooleanSupplier change) {
        operation = () -> successful = change.getAsBoolean();
    }

    protected ChangeCommand(CommandProcessor.Operation write) {
        operation = () -> {
            write.run();
            successful = true;
        };
    }

    @Override public final void execute() {
        successful = false;
        operation.execute();
    }

    public final boolean isSuccessful() {
        return successful;
    }
}
