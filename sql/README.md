# Oracle XE setup and checks

Use a Windows PowerShell terminal in the project root, next to `pom.xml`. Use JDK 25 for both Java and the Maven wrapper. SQL*Plus must be on PATH. The application uses Oracle Database 11g XE on this computer, port 1521, SID XE. The first build needs access to Maven dependencies.

## Existing library

```powershell
.\sql\xe.cmd check
```

This runs the Java tests, checks the Oracle objects and permissions, then opens read-only JDBC transactions through the application code. It does not create accounts, change stored passwords, subscribe readers or write loans. Run it in an interactive terminal. Enter each password locally when prompted.

| Prompt | What to enter |
| --- | --- |
| SYSTEM | Existing local Oracle administrator password |
| LIBRARY_APP | Database password used on the first JavaFX screen |
| reader@example.com | Demo reader's application password |
| operator@example.com | Demo operator's application password |
| admin@example.com | Demo administrator's application password |
| LIBRARY_STAFF | Database password used to open the staff desk |
| LIBRARY_OP_MGR | Database password used for Add Operator |

Look for **LIBRARY SETUP OK** after SQL verification and **ORACLE ROLES OK** after login and report checks. The manager check reads procedure metadata without registering an operator. An inactive subscription is allowed. A missing, disabled or misassigned demo account fails the check.

To check only the schema, use `sqlplus /nolog @sql/check.sql`. For the application, run `.\mvnw.cmd javafx:run`.

## First installation on a new machine

Only use this command on a local XE instance with no library project. The scripts use SQL*Plus and create persistent database objects. Close other installation sessions first.

```powershell
.\sql\xe.cmd fresh
```

1. Provide the existing SYSTEM password. The installer refuses existing library accounts, conflicting roles or old project tables in SYSTEM. It never imports another person's data.
2. Choose distinct Oracle passwords for LIBRARY_OWNER, LIBRARY_APP, LIBRARY_OP_MGR and LIBRARY_STAFF. Remember which password belongs to each account. No default passwords are distributed.
3. After **LIBRARY SETUP OK**, enter the new LIBRARY_OWNER password. The project's SetupDemoAccounts utility asks for three separate application passwords, 15 to 128 characters each. It inserts only missing demo accounts. The catalog starts with five titles and ten copies.
4. Use the passwords from steps 2 and 3 for the role checks. For subsequent runs use `check` or launch JavaFX directly.

If installation stopped after schema verification but before demo accounts were created, run `.\sql\xe.cmd demo`. It checks the schema first, creates missing demo accounts and runs the role checks. Existing demo passwords are preserved.

## Optional end-to-end test

These steps create real loan history. Use the new demo database for this exercise.

1. As the operator, open Readers. Subscribe the demo reader if inactive.
2. As the reader, request an available standard copy using Takeout. Check for Requested in My loans.
3. As the operator, approve that request in Loans. Check for On loan and a due date 30 days after approval. Return the book and check that it is available again.
4. As the administrator, open Readers and Loans. Verify the record and the Add Operator button. Operator approval actions belong to the operator.

## Troubleshooting

- If the build stops, check `java -version`, `.\mvnw.cmd -version` and `where.exe sqlplus` in the same terminal.
- If SQL*Plus reports an ORA, PLS or SP2 error, stop at the first one. Oracle DDL commits implicitly. Do not delete accounts or rerun a partially completed installation blindly. Run the schema-only check to see which objects are present.
- The older `connect_xe.sql` and `install.sql` scripts extend a prepared base schema with the two staff modules. They do not build a new base or repair a partial installation.
- Keep credentials out of source files, command arguments, screenshots and Git. Only share the first error code and the step that failed.
