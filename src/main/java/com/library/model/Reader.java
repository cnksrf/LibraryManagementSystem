
package com.library.model;

// Represents a library reader.
public class Reader extends User {

    private boolean subscribed;

    public Reader(int id, String name, String email) {
        super(id, name, email, "Reader");
        this.subscribed = false;
    }

    public boolean isSubscribed() {
        return subscribed;
    }

    // Updates the reader's subscription status.
    public void setSubscribed(boolean subscribed) {
        this.subscribed = subscribed;
    }
        // Show reader subscription status.
        @Override
        public String toString() {
            String status;

            if (subscribed) {
                status = "Active";
            } else {
                status = "Inactive";
            }

            return super.toString() + " - Subscription: " + status;
        }
    }


