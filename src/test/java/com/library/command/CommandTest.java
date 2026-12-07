package com.library.command;

import com.library.service.UserService;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class CommandTest {

    @Test
    void testAddReaderCommand() {
        UserService service = new UserService();

        AddReaderCommand command = new AddReaderCommand(
                service, 1, "Ahmet", "ahmet@example.com");

        command.execute();

        assertTrue(command.isSuccessful());
        assertEquals(1, service.getTotalUsers());
    }

    @Test
    void testAddOperatorCommand() {
        UserService service = new UserService();

        AddOperatorCommand command = new AddOperatorCommand(
                service, 1, "Mehmet", "mehmet@example.com");

        command.execute();

        assertTrue(command.isSuccessful());
        assertEquals(1, service.getTotalUsers());
    }

    @Test
    void testDuplicateReaderCommand() {
        UserService service = new UserService();

        service.addReader(1, "Ahmet", "ahmet@example.com");

        AddReaderCommand command = new AddReaderCommand(
                service, 1, "Mehmet", "mehmet@example.com");

        command.execute();

        assertFalse(command.isSuccessful());
        assertEquals(1, service.getTotalUsers());
    }
}