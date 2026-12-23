package com.library.command;

import com.library.model.Desk.Action;
import com.library.model.Desk.Page;
import com.library.model.Desk.Row;
import com.library.model.User;
import com.library.service.DeskService;

/** Maps a confirmed staff action to exactly one command. The service rechecks permissions. */
public final class DeskCommands {
    private DeskCommands() {}

    public static ChangeCommand forAction(DeskService service, User actor, Page page, Action action, Row row) {
        if (action == null || page == null || page != action.page) {
            throw new IllegalArgumentException("Select an action on the correct page.");
        }
        return switch (action) {
            case ACCEPT -> new ApproveReaderCommand(service, actor, row);
            case REJECT -> new RejectReaderCommand(service, actor, row);
            case SUBSCRIBE -> new SubscribeCommand(service, actor, row);
            case PAUSE -> new UnsubscribeCommand(service, actor, row);
            case ISSUE -> new ApproveLoanCommand(service, actor, row);
            case DECLINE -> new DeclineLoanCommand(service, actor, row);
            case RETURN_COPY -> new ReturnBookCommand(service, actor, row);
            case ARCHIVE_COPY -> new ArchiveCopyCommand(service, actor, row);
            case WRITE_OFF -> new RemoveBookCommand(service, actor, row);
            case TAKEOUT, ROOM -> throw new IllegalArgumentException("Use the reader catalog to request a title.");
        };
    }
}
