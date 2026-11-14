
package com.library.model;

// Stores common information for library users.
public class User {

    private int id;
    private String name;
    private String email;
    private String role;

    public User(int id, String name, String email, String role) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.role = role;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getRole() {
        return role;
    }

    // Returns the user information as readable text.
    @Override
    public String toString() {
        return id + " - " + name + " - " + email + " - " + role;
    }
}
