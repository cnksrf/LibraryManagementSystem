package com.library.command;

import com.library.model.User;
import com.library.service.AuthenticationService;
import java.util.Optional;

public final class SignInCommand implements Command {
    private final CommandProcessor.Operation login;
    private Optional<User> user = Optional.empty();

    public SignInCommand(AuthenticationService service, String email, String password) {
        login = () -> user = service.login(email, password);
    }

    @Override public void execute() {
        user = Optional.empty();
        login.execute();
    }

    public Optional<User> getUser() { return user; }
}
