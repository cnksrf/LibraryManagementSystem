
package com.library.service;

import com.library.model.User;
import com.library.model.Reader;
import com.library.model.Operator;
import java.util.ArrayList;

// Manages users and prevents duplicate user IDs.
public class UserService {

    private ArrayList<User> users = new ArrayList<>();

    // Adds a reader if the ID is available.
    public boolean addReader(int id, String name, String email) {
        if (findUser(id) != null || !validData(name, email)) {
            return false;
        }

        users.add(new Reader(id, name, email));
        return true;
    }

    // Creates a new library operator.
    public boolean addOperator(int id, String name, String email) {
        if (findUser(id) != null || !validData(name, email)) {
            return false;
        }

        users.add(new Operator(id, name, email));
        return true;
    }

    // Finds a user by their unique ID.
    public User findUser(int id) {
        for (User user : users) {
            if (user.getId() == id) {
                return user;
            }
        }
        return null;
    }

    // Returns all registered users.
    public ArrayList<User> getUsers() {
        return new ArrayList<>(users);
    }

    // Removes a user from the temporary user list.
    public boolean removeUser(int id) {
        User user = findUser(id);

        if (user == null) {
            return false;
        }

        users.remove(user);
        return true;
    }

    // Changes the subscription status of a reader.
    public boolean updateSubscription(int id, boolean subscribed) {
        User user = findUser(id);

        if (user instanceof Reader) {
            Reader reader = (Reader) user;
            reader.setSubscribed(subscribed);
            return true;
        }

        return false;
    }

    // Checks that the required user information is provided.
    private boolean validData(String name, String email) {
        return name != null && !name.isBlank()
                && email != null && !email.isBlank();
    }
}
