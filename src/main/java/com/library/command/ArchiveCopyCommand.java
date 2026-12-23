package com.library.command;

import com.library.model.Desk.Action;
import com.library.model.Desk.Page;
import com.library.model.Desk.Row;
import com.library.model.User;
import com.library.service.DeskService;

public final class ArchiveCopyCommand extends ChangeCommand {
    public ArchiveCopyCommand(DeskService service, User actor, Row row) {
        super(() -> service.change(actor, Page.COPIES, Action.ARCHIVE_COPY, row));
    }
}
