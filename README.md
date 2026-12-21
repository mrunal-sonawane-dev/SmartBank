# SmartBank - Online Banking (Java + JDBC + Oracle) with Web UI

## Setup
1. Run `sql/smartbank_setup.sql` in SQL Developer as user BATCH58 (F5 = Run Script).
   Creates tables, sequences and the default admin.
2. Copy your Oracle JDBC jar (any name, e.g. ojdbc17-23.26.2.0.0.jar) into the `lib` folder.
3. VS Code: install "Extension Pack for Java", then File > Open Folder > SmartBank.
4. Press F5 and choose **SmartBank Web (browser UI)**. The browser opens at http://localhost:8080
   (or run src/com/smartbank/web/WebServer.java).

The old console version is still there: choose **SmartBank Console** in the Run menu.

## Logins
- Customer: register from the website ("Open account"), then sign in with the account number + PIN.
- Admin: admin / admin123

## Project layout
- src/com/smartbank/web   -> web server (JDK built-in HttpServer), JSON API, sessions
- src/com/smartbank/...   -> DAO, utilities and console app
- web/                    -> frontend (index.html, css/style.css, js/app.js) - no libraries needed
- sql/smartbank_setup.sql -> Oracle tables

DB settings: src/com/smartbank/util/DBUtil.java
