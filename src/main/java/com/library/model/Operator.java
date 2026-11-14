
package com.library.model;

// Represents an operator who manages library operations.
public class Operator extends User {

    public Operator(int id, String name, String email) {
        super(id, name, email, "Operator");
    }
}
