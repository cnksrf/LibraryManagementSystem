-- Each successful command is committed by JDBC. A caller can roll back a whole workflow.
SET SQLBLANKLINES ON
CREATE PACKAGE library_owner.lib_desk_v1 AUTHID DEFINER AS
    PROCEDURE register_reader(p_first VARCHAR2,p_last VARCHAR2,p_email VARCHAR2,p_hash VARCHAR2);
    PROCEDURE add_copy(p_actor NUMBER,p_email VARCHAR2,p_inv VARCHAR2,p_title VARCHAR2,
                       p_first VARCHAR2,p_last VARCHAR2,p_category VARCHAR2,p_year NUMBER);
    PROCEDURE perform_action(p_actor NUMBER,p_email VARCHAR2,p_action VARCHAR2,p_target NUMBER);
    PROCEDURE list_rows(p_actor NUMBER,p_email VARCHAR2,p_page VARCHAR2,p_rows OUT SYS_REFCURSOR);
END;
/
SHOW ERRORS PACKAGE library_owner.lib_desk_v1
CREATE PACKAGE BODY library_owner.lib_desk_v1 AS
    PROCEDURE deny_access IS
    BEGIN
        RAISE_APPLICATION_ERROR(-20501,'Account or session not authorized.');
    END;
    PROCEDURE check_actor(p_actor NUMBER,p_email VARCHAR2,p_role VARCHAR2) IS
        v_role users.role%TYPE;
    BEGIN
        IF (p_role='READER' AND SYS_CONTEXT('USERENV','SESSION_USER')<>'LIBRARY_APP')
           OR (p_role<>'READER' AND SYS_CONTEXT('USERENV','SESSION_USER')<>'LIBRARY_STAFF') THEN
            deny_access;
        END IF;
        SELECT UPPER(TRIM(u.role)) INTO v_role FROM users u WHERE u.user_id=p_actor
           AND LOWER(TRIM(u.email))=LOWER(TRIM(p_email)) AND u.account_status='ACTIVE';
        IF NOT (v_role=p_role OR (p_role='STAFF' AND v_role IN ('OPERATOR','ADMINISTRATOR'))) THEN
            deny_access;
        END IF;
    EXCEPTION WHEN NO_DATA_FOUND THEN deny_access;
    END;
    PROCEDURE register_reader(p_first VARCHAR2,p_last VARCHAR2,p_email VARCHAR2,p_hash VARCHAR2) IS
        v_id NUMBER;
        n NUMBER;
    BEGIN
        IF SYS_CONTEXT('USERENV','SESSION_USER')<>'LIBRARY_APP' THEN deny_access; END IF;
        IF TRIM(p_first) IS NULL OR TRIM(p_last) IS NULL OR LENGTHB(p_first)>100 OR LENGTHB(p_last)>100
           OR TRIM(p_email) IS NULL OR LENGTHB(p_email)>150 OR NOT REGEXP_LIKE(p_email,'^[^ @]+@[^ @]+[.][a-z]{2,}$','c')
           OR p_hash IS NULL OR NOT REGEXP_LIKE(p_hash,'^600000:[A-Za-z0-9+/]{22}==:[A-Za-z0-9+/]{43}=$','c') THEN
            RAISE_APPLICATION_ERROR(-20502,'Invalid application.');
        END IF;
        SELECT COUNT(*) INTO n FROM users WHERE LOWER(TRIM(email))=LOWER(TRIM(p_email));
        IF n>0 THEN RAISE_APPLICATION_ERROR(-20503,'Email already in use.'); END IF;
        INSERT INTO users(user_id,first_name,last_name,email,password_hash,role,account_status)
        VALUES(seq_users.NEXTVAL,TRIM(p_first),TRIM(p_last),LOWER(TRIM(p_email)),p_hash,'Reader','PENDING')
        RETURNING user_id INTO v_id;
        INSERT INTO lib_members(reader_id,submitted_at) VALUES(v_id,LOCALTIMESTAMP);
    END;
    PROCEDURE add_copy(p_actor NUMBER,p_email VARCHAR2,p_inv VARCHAR2,p_title VARCHAR2,
                       p_first VARCHAR2,p_last VARCHAR2,p_category VARCHAR2,p_year NUMBER) IS
        a NUMBER;
        c NUMBER;
        b NUMBER;
    BEGIN
        check_actor(p_actor,p_email,'OPERATOR');
        IF TRIM(p_inv) IS NULL OR TRIM(p_title) IS NULL OR TRIM(p_first) IS NULL OR TRIM(p_last) IS NULL
           OR TRIM(p_category) IS NULL OR p_year IS NULL OR p_year<1 OR p_year<>TRUNC(p_year)
           OR p_year>EXTRACT(YEAR FROM SYSDATE) THEN
            RAISE_APPLICATION_ERROR(-20504,'Invalid edition.');
        END IF;
        -- Serialize catalog additions to avoid simultaneous duplicate metadata.
        LOCK TABLE books IN SHARE ROW EXCLUSIVE MODE WAIT 3;
        SELECT MIN(author_id) INTO a FROM authors WHERE LOWER(first_name)=LOWER(p_first) AND LOWER(last_name)=LOWER(p_last);
        IF a IS NULL THEN
            INSERT INTO authors(author_id,first_name,last_name) VALUES(seq_authors.NEXTVAL,p_first,p_last)
            RETURNING author_id INTO a;
        END IF;
        SELECT MIN(category_id) INTO c FROM categories WHERE LOWER(category_name)=LOWER(p_category);
        IF c IS NULL THEN
            INSERT INTO categories(category_id,category_name) VALUES(seq_categories.NEXTVAL,p_category)
            RETURNING category_id INTO c;
        END IF;
        SELECT MIN(t.book_id) INTO b FROM books t JOIN book_authors ba ON ba.book_id=t.book_id
            WHERE LOWER(t.title)=LOWER(p_title) AND t.publication_year=p_year AND ba.author_id=a;
        IF b IS NULL THEN
            INSERT INTO books(book_id,title,publication_year) VALUES(seq_books.NEXTVAL,p_title,p_year)
            RETURNING book_id INTO b;
            INSERT INTO book_authors(book_id,author_id) VALUES(b,a);
        END IF;
        INSERT INTO book_categories(book_id,category_id)
            SELECT b,c FROM dual WHERE NOT EXISTS (SELECT 1 FROM book_categories WHERE book_id=b AND category_id=c);
        INSERT INTO book_copies(copy_id,inventory_number,status,book_id)
            VALUES(seq_book_copies.NEXTVAL,UPPER(TRIM(p_inv)),'AVAILABLE',b);
    END;
    PROCEDURE member_change(p_actor NUMBER,p_action VARCHAR2,p_reader NUMBER) IS
        s users.account_status%TYPE;
        n NUMBER;
    BEGIN
        SELECT account_status INTO s FROM users WHERE user_id=p_reader AND UPPER(TRIM(role))='READER' FOR UPDATE WAIT 3;
        IF p_action IN ('ACCEPT','REJECT') AND s='PENDING' THEN
            UPDATE lib_members SET changed_by=p_actor,
                subscribed=CASE WHEN p_action='ACCEPT' THEN 1 ELSE 0 END,
                approved_at=CASE WHEN p_action='ACCEPT' THEN LOCALTIMESTAMP END
                WHERE reader_id=p_reader AND submitted_at IS NOT NULL AND approved_at IS NULL;
            IF SQL%ROWCOUNT<>1 THEN RAISE_APPLICATION_ERROR(-20505,'Refresh the form.'); END IF;
            UPDATE users SET account_status=CASE WHEN p_action='ACCEPT' THEN 'ACTIVE' ELSE 'REJECTED' END
                WHERE user_id=p_reader;
        ELSIF p_action='SUBSCRIBE' AND s='ACTIVE' THEN
            MERGE INTO lib_members m USING (SELECT p_reader AS rid FROM dual) x ON (x.rid=m.reader_id)
            WHEN MATCHED THEN UPDATE SET subscribed=1,changed_by=p_actor,approved_at=NVL(m.approved_at,LOCALTIMESTAMP)
            WHEN NOT MATCHED THEN INSERT(reader_id,subscribed,changed_by,approved_at)
                VALUES(p_reader,1,p_actor,LOCALTIMESTAMP);
        ELSIF p_action='PAUSE' AND s='ACTIVE' THEN
            SELECT COUNT(*) INTO n FROM loans WHERE reader_id=p_reader AND status IN ('REQUESTED','ON_LOAN');
            IF n>0 THEN RAISE_APPLICATION_ERROR(-20506,'Resolve open loans first.'); END IF;
            UPDATE lib_members SET subscribed=0,changed_by=p_actor WHERE reader_id=p_reader AND subscribed=1;
            IF SQL%ROWCOUNT<>1 THEN RAISE_APPLICATION_ERROR(-20505,'Not subscribed.'); END IF;
        ELSE RAISE_APPLICATION_ERROR(-20505,'Invalid account state.');
        END IF;
    END;
    PROCEDURE reserve_copy(p_actor NUMBER,p_mode VARCHAR2,p_book NUMBER) IS
        n NUMBER;
        v_copy NUMBER;
        s users.account_status%TYPE;
    BEGIN
        SELECT account_status INTO s FROM users WHERE user_id=p_actor FOR UPDATE WAIT 3;
        SELECT COUNT(*) INTO n FROM lib_members WHERE reader_id=p_actor AND subscribed=1;
        IF s<>'ACTIVE' OR n<>1 THEN RAISE_APPLICATION_ERROR(-20507,'Subscription required.'); END IF;
        SELECT COUNT(*) INTO n FROM loans l JOIN book_copies c ON c.copy_id=l.copy_id
            WHERE l.reader_id=p_actor AND c.book_id=p_book AND l.status IN ('REQUESTED','ON_LOAN');
        IF n>0 THEN RAISE_APPLICATION_ERROR(-20508,'Already requested or on loan.'); END IF;
        -- Reserve exactly one free copy. A second request cannot change a reserved row.
        SELECT MIN(c.copy_id) INTO v_copy FROM book_copies c WHERE c.book_id=p_book AND c.status='AVAILABLE'
           AND (p_mode='ROOM' OR NOT EXISTS (SELECT 1 FROM lib_archive a WHERE a.copy_id=c.copy_id));
        IF v_copy IS NULL THEN RAISE_APPLICATION_ERROR(-20509,'No eligible copy.'); END IF;
        SELECT copy_id INTO n FROM book_copies WHERE copy_id=v_copy FOR UPDATE WAIT 3;
        UPDATE book_copies SET status='RESERVED' WHERE copy_id=v_copy AND status='AVAILABLE'
          AND (p_mode='ROOM' OR NOT EXISTS (SELECT 1 FROM lib_archive a WHERE a.copy_id=v_copy));
        IF SQL%ROWCOUNT<>1 THEN RAISE_APPLICATION_ERROR(-20509,'Refresh and retry.'); END IF;
        INSERT INTO loans(loan_id,usage_type,request_date,status,reader_id,copy_id)
            VALUES(seq_loans.NEXTVAL,p_mode,LOCALTIMESTAMP,'REQUESTED',p_actor,v_copy);
    END;
    PROCEDURE loan_change(p_actor NUMBER,p_action VARCHAR2,p_loan NUMBER) IS
        v_copy NUMBER;
        v_reader NUMBER;
        v_state loans.status%TYPE;
        v_mode loans.usage_type%TYPE;
        v_time TIMESTAMP;
        n NUMBER;
    BEGIN
        SELECT reader_id INTO v_reader FROM loans WHERE loan_id=p_loan;
        SELECT user_id INTO n FROM users WHERE user_id=v_reader FOR UPDATE WAIT 3;
        SELECT copy_id,status,usage_type INTO v_copy,v_state,v_mode FROM loans
            WHERE loan_id=p_loan AND reader_id=v_reader FOR UPDATE WAIT 3;
        SELECT copy_id INTO n FROM book_copies WHERE copy_id=v_copy FOR UPDATE WAIT 3;
        v_time := LOCALTIMESTAMP;
        IF p_action='ISSUE' AND v_state='REQUESTED' THEN
            SELECT COUNT(*) INTO n FROM lib_members m JOIN users u ON u.user_id=m.reader_id
                WHERE m.reader_id=v_reader AND m.subscribed=1 AND u.account_status='ACTIVE' AND UPPER(u.role)='READER';
            IF n<>1 THEN RAISE_APPLICATION_ERROR(-20507,'Subscription required.'); END IF;
            UPDATE book_copies SET status='BORROWED' WHERE copy_id=v_copy AND status='RESERVED'
                AND (v_mode='ROOM' OR NOT EXISTS (SELECT 1 FROM lib_archive WHERE copy_id=v_copy));
            IF SQL%ROWCOUNT<>1 THEN RAISE_APPLICATION_ERROR(-20510,'Copy unavailable.'); END IF;
            UPDATE loans SET status='ON_LOAN',approval_date=v_time,operator_id=p_actor,
                due_date=v_time+INTERVAL '30' DAY WHERE loan_id=p_loan;
        ELSIF p_action='DECLINE' AND v_state='REQUESTED' THEN
            UPDATE book_copies SET status='AVAILABLE' WHERE copy_id=v_copy AND status='RESERVED';
            IF SQL%ROWCOUNT<>1 THEN RAISE_APPLICATION_ERROR(-20510,'Copy unavailable.'); END IF;
            UPDATE loans SET status='DECLINED',operator_id=p_actor WHERE loan_id=p_loan;
        ELSIF p_action='RETURN_COPY' AND v_state='ON_LOAN' THEN
            UPDATE book_copies SET status='AVAILABLE' WHERE copy_id=v_copy AND status='BORROWED';
            IF SQL%ROWCOUNT<>1 THEN RAISE_APPLICATION_ERROR(-20510,'Copy unavailable.'); END IF;
            UPDATE loans SET status='RETURNED',return_date=v_time WHERE loan_id=p_loan;
        ELSE RAISE_APPLICATION_ERROR(-20511,'Loan state has changed.');
        END IF;
    END;
    PROCEDURE perform_action(p_actor NUMBER,p_email VARCHAR2,p_action VARCHAR2,p_target NUMBER) IS
        n NUMBER;
    BEGIN
        IF p_action IN ('TAKEOUT','ROOM') THEN
            check_actor(p_actor,p_email,'READER');
            reserve_copy(p_actor,p_action,p_target);
            RETURN;
        END IF;
        check_actor(p_actor,p_email,'OPERATOR');
        IF p_action IN ('ACCEPT','REJECT','SUBSCRIBE','PAUSE') THEN
            member_change(p_actor,p_action,p_target);
        ELSIF p_action IN ('ISSUE','DECLINE','RETURN_COPY') THEN
            loan_change(p_actor,p_action,p_target);
        ELSIF p_action IN ('ARCHIVE_COPY','WRITE_OFF') THEN
            SELECT copy_id INTO n FROM book_copies WHERE copy_id=p_target AND status='AVAILABLE' FOR UPDATE WAIT 3;
            IF p_action='ARCHIVE_COPY' THEN
                INSERT INTO lib_archive(copy_id,archived_at,operator_id) VALUES(p_target,LOCALTIMESTAMP,p_actor);
            ELSE
                UPDATE book_copies SET status='WRITTEN_OFF' WHERE copy_id=p_target AND status='AVAILABLE';
                IF SQL%ROWCOUNT<>1 THEN RAISE_APPLICATION_ERROR(-20510,'Copy unavailable.'); END IF;
            END IF;
        ELSE deny_access;
        END IF;
    EXCEPTION WHEN NO_DATA_FOUND THEN RAISE_APPLICATION_ERROR(-20512,'Record missing or unavailable.');
    END;
    -- Every list returns a stable key, state, heading, detail and reader key. No credential columns.
    PROCEDURE list_rows(p_actor NUMBER,p_email VARCHAR2,p_page VARCHAR2,p_rows OUT SYS_REFCURSOR) IS
    BEGIN
        IF p_page='MY_LOANS' THEN
            check_actor(p_actor,p_email,'READER');
        ELSE
            check_actor(p_actor,p_email,'STAFF');
        END IF;
        IF p_page IN ('LOANS','MY_LOANS') THEN
            OPEN p_rows FOR
            SELECT l.loan_id,l.status,
                CASE WHEN l.status='ON_LOAN' AND l.due_date<LOCALTIMESTAMP THEN 'OVERDUE  /  ' END
                || b.title || '  /  ' || c.inventory_number,
                u.email || '  /  ' || l.usage_type || '  /  Requested ' || TO_CHAR(l.request_date,'DD Mon YYYY')
                || CASE WHEN l.due_date IS NOT NULL THEN '  /  Due ' || TO_CHAR(l.due_date,'DD Mon YYYY HH24:MI') END
                || CASE WHEN l.return_date IS NOT NULL THEN '  /  Returned ' || TO_CHAR(l.return_date,'DD Mon YYYY') END, l.reader_id
            FROM loans l JOIN users u ON u.user_id=l.reader_id JOIN book_copies c ON c.copy_id=l.copy_id
            JOIN books b ON b.book_id=c.book_id WHERE p_page='LOANS' OR l.reader_id=p_actor
            ORDER BY CASE l.status WHEN 'REQUESTED' THEN 0 WHEN 'ON_LOAN' THEN 1 ELSE 2 END,l.request_date DESC;
        ELSIF p_page='FORMS' THEN
            OPEN p_rows FOR SELECT u.user_id,u.account_status,u.first_name||' '||u.last_name,
              u.email || '  /  Submitted ' || TO_CHAR(m.submitted_at,'DD Mon YYYY HH24:MI')
              || CASE WHEN m.approved_at IS NOT NULL THEN '  /  Approved '||TO_CHAR(m.approved_at,'DD Mon YYYY') END, u.user_id
            FROM lib_members m JOIN users u ON u.user_id=m.reader_id
            WHERE m.submitted_at IS NOT NULL ORDER BY CASE WHEN u.account_status='PENDING' THEN 0 ELSE 1 END,m.submitted_at DESC;
        ELSIF p_page='READERS' THEN
            OPEN p_rows FOR SELECT u.user_id,CASE WHEN m.subscribed=1 THEN 'SUBSCRIBED' ELSE 'INACTIVE' END,
              u.first_name||' '||u.last_name||'  /  '||u.email,
              'Approved ' || NVL(TO_CHAR(m.approved_at,'DD Mon YYYY'),'date unknown') ||
              '  /  Loans ' || NVL(t.total_count,0) || '  /  ' ||
              CASE WHEN t.late_count>0 THEN 'Non-loyal' WHEN t.returned_count>0 THEN 'Loyal' ELSE 'Unrated' END, u.user_id
            FROM users u LEFT JOIN lib_members m ON m.reader_id=u.user_id
            LEFT JOIN (SELECT reader_id,COUNT(*) total_count, COUNT(return_date) returned_count,
                COUNT(CASE WHEN NVL(return_date,LOCALTIMESTAMP)>due_date THEN 1 END) late_count
                FROM loans WHERE status IN ('RETURNED','ON_LOAN') GROUP BY reader_id) t ON t.reader_id=u.user_id
            WHERE UPPER(u.role)='READER' AND u.account_status='ACTIVE' ORDER BY u.last_name,u.first_name;
        ELSIF p_page='COPIES' THEN
            OPEN p_rows FOR SELECT c.copy_id,
              CASE WHEN c.status='AVAILABLE' AND a.copy_id IS NOT NULL THEN 'ROOM ONLY' ELSE c.status END,
              c.inventory_number || '  /  ' || b.title,
              'Edition ' || NVL(TO_CHAR(b.publication_year),'unknown') ||
              CASE WHEN a.copy_id IS NULL THEN '  /  Standard' ELSE '  /  Archived '||TO_CHAR(a.archived_at,'DD Mon YYYY') END, 0
            FROM book_copies c JOIN books b ON b.book_id=c.book_id LEFT JOIN lib_archive a ON a.copy_id=c.copy_id
            ORDER BY b.title,c.inventory_number;
        ELSIF p_page='ALERTS' THEN
            OPEN p_rows FOR
            SELECT u.user_id,'PROFILE',u.first_name||' '||u.last_name,u.email||'  /  Review in Forms', u.user_id
              FROM users u WHERE UPPER(u.role)='READER' AND u.account_status='PENDING'
            UNION ALL
            SELECT l.loan_id,'OVERDUE',b.title||'  /  '||c.inventory_number,
                u.email||'  /  Due '||TO_CHAR(l.due_date,'DD Mon YYYY HH24:MI'), l.reader_id
              FROM loans l JOIN users u ON u.user_id=l.reader_id JOIN book_copies c ON c.copy_id=l.copy_id
              JOIN books b ON b.book_id=c.book_id WHERE l.status='ON_LOAN' AND l.due_date<LOCALTIMESTAMP
            UNION ALL
            SELECT c.copy_id,'ARCHIVE',b.title||'  /  '||c.inventory_number,
                'Edition '||b.publication_year||'  /  Consider reading room use only', 0
              FROM book_copies c JOIN books b ON b.book_id=c.book_id
              WHERE b.publication_year<=EXTRACT(YEAR FROM SYSDATE)-20 AND c.status='AVAILABLE'
                AND NOT EXISTS (SELECT 1 FROM lib_archive a WHERE a.copy_id=c.copy_id);
        ELSE deny_access;
        END IF;
    END;
END;
/
SHOW ERRORS PACKAGE BODY library_owner.lib_desk_v1
