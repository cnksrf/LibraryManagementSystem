package com.library.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class UserServiceTest {

    @Test
    void testAddReader() {
        UserService service = new UserService();

        assertTrue(service.addReader(
                1, "Ahmet", "ahmet@example.com"));

        assertEquals(1, service.getTotalUsers());
    }

    @Test
    void testAddOperator() {
        UserService service = new UserService();

        assertTrue(service.addOperator(
                1, "Mehmet", "mehmet@example.com"));

        assertEquals(1, service.getTotalUsers());
    }

    @Test
    void testFindUser() {
        UserService service = new UserService();

        service.addReader(1, "Ahmet", "ahmet@example.com");

        assertNotNull(service.findUser(1));
        assertNull(service.findUser(99));
    }

    @Test
    void testRemoveUser() {
        UserService service = new UserService();

        service.addReader(1, "Ahmet", "ahmet@example.com");

        assertTrue(service.removeUser(1));
        assertEquals(0, service.getTotalUsers());
    }

    @Test
    void testDuplicateUser() {
        UserService service = new UserService();

        service.addReader(1, "Ahmet", "ahmet@example.com");

        assertFalse(service.addReader(
                1, "Mehmet", "mehmet@example.com"));

        assertEquals(1, service.getTotalUsers());
    }

    @Test
    void testSubscription() {
        UserService service = new UserService();

        service.addReader(1, "Ahmet", "ahmet@example.com");

        assertTrue(service.updateSubscription(1, true));
        assertEquals(1, service.getActiveSubscriptionsCount());

        assertTrue(service.updateSubscription(1, false));
        assertEquals(0, service.getActiveSubscriptionsCount());
    }
}