# Library Management System

JavaFX desktop application with a local Oracle XE database. Readers browse the catalog and request books. Operators manage applications, subscriptions, copies, loans and returns. Administrators review reports and create operators.

Each PC runs its own database. Both installations start with the same catalog and demo identities. The other PC can be switched off. Git updates the code. Changes to accounts, books and loans stay on the PC where they were made.

## Start on Windows

Install JDK 25 and Oracle Database 11g XE with SQL*Plus. Start the local XE database and listener on port 1521 with SID XE. Put SQL*Plus on PATH and point JAVA_HOME at the JDK. The first build downloads Maven and dependencies through the included wrapper.

Double-click **Library.cmd** and choose an option, or use PowerShell in the folder containing this README.

| Option | PowerShell command | When to use it |
| --- | --- | --- |
| 1 | `.\Library.cmd run` | Open the application on a configured PC. |
| 2 | `.\Library.cmd setup` | Install on a **new** local XE database, check the result and open the application. |
| 3 | `.\Library.cmd check` | Run the tests and inspect an existing library without changing its data. |

If this PC already has a library, choose **1** or **3**. Updating the code does not require a new database.

## Set up another PC

1. Clone this repository or extract its ZIP. Choose **2** once. The installer runs the tests before opening SQL*Plus.
2. Enter the existing local SYSTEM password. Choose separate local Oracle passwords for LIBRARY_OWNER, LIBRARY_APP, LIBRARY_OP_MGR and LIBRARY_STAFF when prompted. Keep those passwords on this PC.
3. After **LIBRARY SETUP OK**, enter the new LIBRARY_OWNER password. Set three distinct demo passwords, each 15–128 characters. For identical demo logins on both PCs, agree on the same password for each respective demo account privately. No passwords are included in Git.
4. Enter the local LIBRARY_APP, LIBRARY_STAFF and LIBRARY_OP_MGR passwords for the connection checks. Watch for **ORACLE ROLES OK**. The application opens automatically.

A clean installation includes five titles, ten available copies and a subscribed demo reader. The installer stops before creating objects if it detects an existing library. If an installation is interrupted, follow [the recovery guide](sql/README.md#troubleshooting) before running another command.

## Sign in

Enter the local **LIBRARY_APP** password on the connection screen. On the email screen, **Demo accounts** fills the email only. Enter the corresponding application password.

| Account | Try this |
| --- | --- |
| `reader@example.com` | Select *1984*, choose **Takeout** and check **My loans**. |
| `operator@example.com` | Open **Loans**, approve the request and return the book. The due date is 30 days after approval. |
| `admin@example.com` | Inspect **Readers** and **Ratings**, or open **Add Operator**. |

Staff sign-in also requires the local LIBRARY_STAFF password. Creating an operator requires LIBRARY_OP_MGR. To see a request in both roles, sign out and back in **on the same PC**, or run two clients against that PC's XE instance.

For the SQL entry points, recovery steps and a longer functional check, see [Oracle XE setup and checks](sql/README.md).
