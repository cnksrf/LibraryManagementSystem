package com.library.command;

import com.library.model.Desk.Page;
import com.library.model.Desk.Row;
import com.library.model.User;
import com.library.service.ReportCsv;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.util.List;

public final class ExportReportCommand implements Command {
    private final User actor;
    private final Page page;
    private final List<Row> rows;
    private final Writer output;

    public ExportReportCommand(User actor, Page page, List<Row> rows, Writer output) {
        this.actor = actor;
        this.page = page;
        this.rows = List.copyOf(rows);
        this.output = output;
    }

    @Override public void execute() {
        try {
            ReportCsv.write(actor, page, rows, output);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
