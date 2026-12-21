package com.smartbank.web;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.smartbank.dao.AccountDAO;
import com.smartbank.dao.AccountDAO.Account;
import com.smartbank.dao.TransactionDAO;
import com.smartbank.util.DBUtil;
import com.smartbank.util.Security;
import com.smartbank.util.Validator;

/** All banking operations used by the web UI. Every method returns data (no printing). */
public final class BankApi {

    private static final BigDecimal MIN_DEPOSIT = new BigDecimal("500.00");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("10000000");

    private BankApi() {
    }

    // =================================================================
    //  helpers
    // =================================================================
    static String str(Map<String, Object> b, String key) {
        Object v = b.get(key);
        if (v == null) {
            return "";
        }
        if (v instanceof BigDecimal) {
            return ((BigDecimal) v).toPlainString();
        }
        return String.valueOf(v).trim();
    }

    static BigDecimal amount(String s) {
        if (s.isEmpty()) {
            throw new BankException("Please enter an amount.");
        }
        BigDecimal b;
        try {
            b = new BigDecimal(s.replace(",", ""));
        } catch (NumberFormatException e) {
            throw new BankException("Please enter a valid amount.");
        }
        if (b.signum() <= 0) {
            throw new BankException("Amount must be greater than zero.");
        }
        if (b.scale() > 2) {
            throw new BankException("Amount can have at most 2 decimal places.");
        }
        if (b.compareTo(MAX_AMOUNT) > 0) {
            throw new BankException("Amount is too large (maximum \u20B91,00,00,000 per transaction).");
        }
        return b.setScale(2);
    }

    private static List<Map<String, Object>> rows(Connection con, String sql, Object... params) throws SQLException {
        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData md = rs.getMetaData();
                int n = md.getColumnCount();
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    for (int c = 1; c <= n; c++) {
                        m.put(md.getColumnLabel(c), rs.getObject(c));
                    }
                    out.add(m);
                }
            }
        }
        return out;
    }

    private static Map<String, Object> one(Connection con, String sql, Object... params) throws SQLException {
        List<Map<String, Object>> r = rows(con, sql, params);
        return r.isEmpty() ? null : r.get(0);
    }

    private static boolean exists(Connection con, String column, String value, String excludeCustomer) throws SQLException {
        // column is always one of our own constants, never user input
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT COUNT(*) FROM customer WHERE " + column + " = ? AND customer_id <> ?")) {
            ps.setString(1, value);
            ps.setString(2, excludeCustomer == null ? "-" : excludeCustomer);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    private static void requireActive(Account a) {
        if (a == null) {
            throw new BankException(404, "Account not found.");
        }
        if (!a.isActive()) {
            throw new BankException(403, "Your account is " + a.status + ". Please contact the bank.");
        }
    }

    private static Map<String, Object> receipt(BigDecimal amt, BigDecimal newBal, long txn, String description) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("amount", amt);
        r.put("balance", newBal);
        r.put("txnId", "TXN" + txn);
        r.put("description", description);
        r.put("date", LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString());
        return r;
    }

    // ---- brute-force protection: 5 wrong attempts -> locked for 2 minutes
    private static final Map<String, long[]> FAILS = new HashMap<>();

    private static synchronized void checkLock(String key) {
        long[] f = FAILS.get(key);
        if (f != null && f[1] > System.currentTimeMillis()) {
            long secs = (f[1] - System.currentTimeMillis()) / 1000 + 1;
            throw new BankException(429, "Too many failed attempts. Try again in " + secs + " seconds.");
        }
    }

    private static synchronized void failed(String key) {
        long[] f = FAILS.computeIfAbsent(key, k -> new long[2]);
        if (f[1] != 0 && f[1] <= System.currentTimeMillis()) {
            f[0] = 0;
            f[1] = 0;
        }
        f[0]++;
        if (f[0] >= 5) {
            f[1] = System.currentTimeMillis() + 120_000;
            f[0] = 0;
        }
    }

    private static synchronized void succeeded(String key) {
        FAILS.remove(key);
    }

    // =================================================================
    //  registration & login
    // =================================================================
    public static Map<String, Object> register(Map<String, Object> b) throws SQLException {
        String name = str(b, "name");
        String dob = str(b, "dob");
        String mobile = str(b, "mobile");
        String email = str(b, "email").toLowerCase();
        String address = str(b, "address");
        String aadhaar = str(b, "aadhaar").replaceAll("\\s", "");
        String pan = str(b, "pan").toUpperCase();
        String pin = str(b, "pin");
        String pin2 = str(b, "confirmPin");

        if (!Validator.isName(name)) {
            throw new BankException("Name must be 2-60 characters (letters, spaces and dots only).");
        }
        LocalDate d;
        try {
            d = LocalDate.parse(dob);
        } catch (Exception e) {
            throw new BankException("Please enter a valid date of birth.");
        }
        if (d.isAfter(LocalDate.now().minusYears(18))) {
            throw new BankException("You must be at least 18 years old to open an account.");
        }
        if (d.isBefore(LocalDate.now().minusYears(110))) {
            throw new BankException("Please enter a valid date of birth.");
        }
        if (!Validator.isMobile(mobile)) {
            throw new BankException("Mobile number must be 10 digits and start with 6-9.");
        }
        if (!Validator.isEmail(email)) {
            throw new BankException("Please enter a valid email address.");
        }
        if (!Validator.isAddress(address)) {
            throw new BankException("Address must be 5-200 characters.");
        }
        if (!Validator.isAadhaar(aadhaar)) {
            throw new BankException("Aadhaar number must be exactly 12 digits.");
        }
        if (!Validator.isPan(pan)) {
            throw new BankException("PAN must look like ABCDE1234F.");
        }
        if (!Validator.isPin(pin)) {
            throw new BankException("PIN must be exactly 4 digits.");
        }
        if (!pin.equals(pin2)) {
            throw new BankException("PIN and Confirm PIN do not match.");
        }
        BigDecimal deposit = amount(str(b, "deposit"));
        if (deposit.compareTo(MIN_DEPOSIT) < 0) {
            throw new BankException("Minimum initial deposit is \u20B9500.");
        }

        try (Connection con = DBUtil.requireCon()) {
            if (exists(con, "mobile", mobile, null)) {
                throw new BankException(409, "This mobile number is already registered.");
            }
            if (exists(con, "email", email, null)) {
                throw new BankException(409, "This email is already registered.");
            }
            if (exists(con, "aadhaar", aadhaar, null)) {
                throw new BankException(409, "This Aadhaar number is already registered.");
            }
            if (exists(con, "pan", pan, null)) {
                throw new BankException(409, "This PAN is already registered.");
            }

            con.setAutoCommit(false);
            try {
                String customerId = "CUST" + DBUtil.nextVal(con, "seq_customer");
                String accountNo = "SB" + DBUtil.nextVal(con, "seq_account");
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO customer (customer_id, name, dob, mobile, email, address, aadhaar, pan) "
                      + "VALUES (?,?,?,?,?,?,?,?)")) {
                    ps.setString(1, customerId);
                    ps.setString(2, name);
                    ps.setDate(3, Date.valueOf(d));
                    ps.setString(4, mobile);
                    ps.setString(5, email);
                    ps.setString(6, address);
                    ps.setString(7, aadhaar);
                    ps.setString(8, pan);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO account (account_number, customer_id, pin_hash, balance, status) "
                      + "VALUES (?,?,?,?, 'ACTIVE')")) {
                    ps.setString(1, accountNo);
                    ps.setString(2, customerId);
                    ps.setString(3, Security.hash(pin));
                    ps.setBigDecimal(4, deposit);
                    ps.executeUpdate();
                }
                long txn = TransactionDAO.record(con, accountNo, "CREDIT", "DEPOSIT", deposit, deposit,
                        "Initial deposit", "SUCCESS");
                con.commit();

                Map<String, Object> r = new LinkedHashMap<>();
                r.put("customerId", customerId);
                r.put("account", accountNo);
                r.put("name", name);
                r.put("balance", deposit);
                r.put("txnId", "TXN" + txn);
                return r;
            } catch (SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            }
        }
    }

    public static Map<String, Object> login(Map<String, Object> b) throws SQLException {
        String acc = str(b, "account").toUpperCase();
        String pin = str(b, "pin");
        if (acc.isEmpty() || pin.isEmpty()) {
            throw new BankException("Enter your account number and PIN.");
        }
        String key = "C:" + acc;
        checkLock(key);
        try (Connection con = DBUtil.requireCon()) {
            Map<String, Object> r = one(con,
                    "SELECT a.status AS \"status\", c.name AS \"name\" FROM account a "
                  + "JOIN customer c ON c.customer_id = a.customer_id "
                  + "WHERE a.account_number = ? AND a.pin_hash = ?", acc, Security.hash(pin));
            if (r == null) {
                failed(key);
                throw new BankException(401, "Invalid account number or PIN.");
            }
            succeeded(key);
            String status = (String) r.get("status");
            if (!"ACTIVE".equals(status)) {
                throw new BankException(403, "Your account is " + status + ". Please contact the bank.");
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("account", acc);
            out.put("name", r.get("name"));
            return out;
        }
    }

    public static Map<String, Object> adminLogin(Map<String, Object> b) throws SQLException {
        String user = str(b, "username");
        String pass = str(b, "password");
        if (user.isEmpty() || pass.isEmpty()) {
            throw new BankException("Enter username and password.");
        }
        String key = "A:" + user.toLowerCase();
        checkLock(key);
        try (Connection con = DBUtil.requireCon()) {
            Map<String, Object> r = one(con,
                    "SELECT username AS \"username\" FROM admin_user WHERE username = ? AND password_hash = ?",
                    user, Security.hash(pass));
            if (r == null) {
                failed(key);
                throw new BankException(401, "Invalid username or password.");
            }
            succeeded(key);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("username", r.get("username"));
            return out;
        }
    }

    // =================================================================
    //  customer
    // =================================================================
    public static Map<String, Object> me(String acc) throws SQLException {
        try (Connection con = DBUtil.requireCon()) {
            Map<String, Object> m = one(con,
                    "SELECT c.customer_id AS \"customerId\", c.name AS \"name\", c.mobile AS \"mobile\", "
                  + "c.email AS \"email\", c.address AS \"address\", c.aadhaar AS \"aadhaar\", c.pan AS \"pan\", "
                  + "TO_CHAR(c.dob,'YYYY-MM-DD') AS \"dob\", a.balance AS \"balance\", a.status AS \"status\", "
                  + "TO_CHAR(a.opened_at,'YYYY-MM-DD') AS \"opened\" "
                  + "FROM account a JOIN customer c ON c.customer_id = a.customer_id WHERE a.account_number = ?", acc);
            if (m == null) {
                throw new BankException(404, "Account not found.");
            }
            String aadhaar = String.valueOf(m.get("aadhaar"));
            m.put("aadhaar", "XXXX XXXX " + aadhaar.substring(Math.max(0, aadhaar.length() - 4)));
            m.put("account", acc);

            Map<String, Object> flow = one(con,
                    "SELECT NVL(SUM(CASE WHEN txn_type='CREDIT' THEN amount END),0) AS \"moneyIn\", "
                  + "NVL(SUM(CASE WHEN txn_type='DEBIT' THEN amount END),0) AS \"moneyOut\" "
                  + "FROM transactions WHERE account_number = ? AND status = 'SUCCESS' AND txn_date >= SYSDATE - 30", acc);
            m.put("moneyIn", flow.get("moneyIn"));
            m.put("moneyOut", flow.get("moneyOut"));
            return m;
        }
    }

    public static List<Map<String, Object>> statement(String acc, int limit) throws SQLException {
        int n = Math.max(1, Math.min(limit, 100));
        try (Connection con = DBUtil.requireCon()) {
            return rows(con,
                    "SELECT 'TXN' || txn_id AS \"id\", TO_CHAR(txn_date,'YYYY-MM-DD\"T\"HH24:MI:SS') AS \"txnDate\", "
                  + "txn_type AS \"type\", category AS \"category\", amount AS \"amount\", "
                  + "balance_after AS \"balanceAfter\", description AS \"description\", status AS \"status\" "
                  + "FROM transactions WHERE account_number = ? ORDER BY txn_id DESC FETCH FIRST " + n + " ROWS ONLY", acc);
        }
    }

    public static Map<String, Object> deposit(String acc, Map<String, Object> b) throws SQLException {
        BigDecimal amt = amount(str(b, "amount"));
        try (Connection con = DBUtil.requireCon()) {
            con.setAutoCommit(false);
            try {
                Account a = AccountDAO.lock(con, acc);
                requireActive(a);
                BigDecimal nb = a.balance.add(amt);
                AccountDAO.setBalance(con, acc, nb);
                long id = TransactionDAO.record(con, acc, "CREDIT", "DEPOSIT", amt, nb, "Cash deposit", "SUCCESS");
                con.commit();
                return receipt(amt, nb, id, "Cash deposit");
            } catch (SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            }
        }
    }

    public static Map<String, Object> withdraw(String acc, Map<String, Object> b) throws SQLException {
        BigDecimal amt = amount(str(b, "amount"));
        try (Connection con = DBUtil.requireCon()) {
            con.setAutoCommit(false);
            try {
                Account a = AccountDAO.lock(con, acc);
                requireActive(a);
                if (a.balance.compareTo(amt) < 0) {
                    TransactionDAO.record(con, acc, "DEBIT", "WITHDRAW", amt, a.balance,
                            "Failed withdrawal - insufficient balance", "FAILED");
                    con.commit();
                    throw new BankException("Insufficient balance. Available: \u20B9" + a.balance.toPlainString());
                }
                BigDecimal nb = a.balance.subtract(amt);
                AccountDAO.setBalance(con, acc, nb);
                long id = TransactionDAO.record(con, acc, "DEBIT", "WITHDRAW", amt, nb, "Cash withdrawal", "SUCCESS");
                con.commit();
                return receipt(amt, nb, id, "Cash withdrawal");
            } catch (SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            }
        }
    }

    /** Shows a masked receiver name so the sender can double-check before sending. */
    public static Map<String, Object> lookup(String self, String account) throws SQLException {
        String acc = account == null ? "" : account.trim().toUpperCase();
        if (acc.isEmpty()) {
            throw new BankException("Enter the receiver's account number.");
        }
        if (acc.equals(self)) {
            throw new BankException("You cannot transfer money to your own account.");
        }
        try (Connection con = DBUtil.requireCon()) {
            Map<String, Object> r = one(con,
                    "SELECT c.name AS \"name\", a.status AS \"status\" FROM account a "
                  + "JOIN customer c ON c.customer_id = a.customer_id WHERE a.account_number = ?", acc);
            if (r == null) {
                throw new BankException(404, "No account found with this number.");
            }
            if (!"ACTIVE".equals(r.get("status"))) {
                throw new BankException(400, "This account cannot receive money right now.");
            }
            StringBuilder masked = new StringBuilder();
            for (String part : String.valueOf(r.get("name")).split("\\s+")) {
                if (part.isEmpty()) {
                    continue;
                }
                if (masked.length() > 0) {
                    masked.append(' ');
                }
                masked.append(part.charAt(0));
                for (int k = 1; k < part.length(); k++) {
                    masked.append('*');
                }
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("account", acc);
            out.put("name", masked.toString());
            return out;
        }
    }

    public static Map<String, Object> transfer(String acc, Map<String, Object> b) throws SQLException {
        String to = str(b, "to").toUpperCase();
        BigDecimal amt = amount(str(b, "amount"));
        if (to.isEmpty()) {
            throw new BankException("Enter the receiver's account number.");
        }
        if (to.equals(acc)) {
            throw new BankException("You cannot transfer money to your own account.");
        }
        try (Connection con = DBUtil.requireCon()) {
            con.setAutoCommit(false);
            try {
                // lock both rows in a fixed order so two transfers can never deadlock
                String first = acc.compareTo(to) < 0 ? acc : to;
                String second = first.equals(acc) ? to : acc;
                Account a1 = AccountDAO.lock(con, first);
                Account a2 = AccountDAO.lock(con, second);
                Account sender = first.equals(acc) ? a1 : a2;
                Account receiver = first.equals(acc) ? a2 : a1;

                requireActive(sender);
                if (receiver == null) {
                    throw new BankException(404, "Receiver account not found.");
                }
                if (!receiver.isActive()) {
                    throw new BankException("Receiver account is " + receiver.status + ". Transfer not possible.");
                }
                if (sender.balance.compareTo(amt) < 0) {
                    TransactionDAO.record(con, acc, "DEBIT", "TRANSFER", amt, sender.balance,
                            "Failed transfer to " + to + " - insufficient balance", "FAILED");
                    con.commit();
                    throw new BankException("Insufficient balance. Available: \u20B9" + sender.balance.toPlainString());
                }
                BigDecimal senderNew = sender.balance.subtract(amt);
                BigDecimal receiverNew = receiver.balance.add(amt);
                AccountDAO.setBalance(con, acc, senderNew);
                AccountDAO.setBalance(con, to, receiverNew);
                long id = TransactionDAO.record(con, acc, "DEBIT", "TRANSFER", amt, senderNew,
                        "Transfer to " + to, "SUCCESS");
                TransactionDAO.record(con, to, "CREDIT", "TRANSFER", amt, receiverNew,
                        "Transfer from " + acc, "SUCCESS");
                con.commit();
                Map<String, Object> r = receipt(amt, senderNew, id, "Transfer to " + to);
                r.put("from", acc);
                r.put("to", to);
                return r;
            } catch (SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            }
        }
    }

    public static Map<String, Object> changePin(String acc, Map<String, Object> b) throws SQLException {
        String oldPin = str(b, "oldPin");
        String newPin = str(b, "newPin");
        String confirm = str(b, "confirmPin");
        try (Connection con = DBUtil.requireCon()) {
            String key = "P:" + acc;
            checkLock(key);
            Map<String, Object> ok = one(con,
                    "SELECT 1 AS \"x\" FROM account WHERE account_number = ? AND pin_hash = ?", acc, Security.hash(oldPin));
            if (ok == null) {
                failed(key);
                throw new BankException("Your current PIN is incorrect.");
            }
            succeeded(key);
            if (!Validator.isPin(newPin)) {
                throw new BankException("New PIN must be exactly 4 digits.");
            }
            if (!newPin.equals(confirm)) {
                throw new BankException("New PIN and Confirm PIN do not match.");
            }
            if (newPin.equals(oldPin)) {
                throw new BankException("New PIN must be different from the current PIN.");
            }
            try (PreparedStatement ps = con.prepareStatement("UPDATE account SET pin_hash = ? WHERE account_number = ?")) {
                ps.setString(1, Security.hash(newPin));
                ps.setString(2, acc);
                ps.executeUpdate();
            }
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("ok", Boolean.TRUE);
            return r;
        }
    }

    public static Map<String, Object> updateProfile(String acc, Map<String, Object> b) throws SQLException {
        String mobile = str(b, "mobile");
        String email = str(b, "email").toLowerCase();
        String address = str(b, "address");
        if (!Validator.isMobile(mobile)) {
            throw new BankException("Mobile number must be 10 digits and start with 6-9.");
        }
        if (!Validator.isEmail(email)) {
            throw new BankException("Please enter a valid email address.");
        }
        if (!Validator.isAddress(address)) {
            throw new BankException("Address must be 5-200 characters.");
        }
        try (Connection con = DBUtil.requireCon()) {
            Map<String, Object> c = one(con, "SELECT customer_id AS \"id\" FROM account WHERE account_number = ?", acc);
            if (c == null) {
                throw new BankException(404, "Account not found.");
            }
            String cid = (String) c.get("id");
            if (exists(con, "mobile", mobile, cid)) {
                throw new BankException(409, "This mobile number is used by another customer.");
            }
            if (exists(con, "email", email, cid)) {
                throw new BankException(409, "This email is used by another customer.");
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE customer SET mobile = ?, email = ?, address = ? WHERE customer_id = ?")) {
                ps.setString(1, mobile);
                ps.setString(2, email);
                ps.setString(3, address);
                ps.setString(4, cid);
                ps.executeUpdate();
            }
        }
        return me(acc);
    }

    public static Map<String, Object> closeOwnAccount(String acc, Map<String, Object> b) throws SQLException {
        String pin = str(b, "pin");
        try (Connection con = DBUtil.requireCon()) {
            con.setAutoCommit(false);
            try {
                Account a = AccountDAO.lock(con, acc);
                if (a == null) {
                    throw new BankException(404, "Account not found.");
                }
                Map<String, Object> ok = one(con,
                        "SELECT 1 AS \"x\" FROM account WHERE account_number = ? AND pin_hash = ?", acc, Security.hash(pin));
                if (ok == null) {
                    throw new BankException("Incorrect PIN.");
                }
                if (a.balance.signum() != 0) {
                    throw new BankException("Balance must be \u20B90.00 to close the account. Current balance: \u20B9"
                            + a.balance.toPlainString() + ". Please withdraw or transfer it first.");
                }
                try (PreparedStatement ps = con.prepareStatement("UPDATE account SET status = 'CLOSED' WHERE account_number = ?")) {
                    ps.setString(1, acc);
                    ps.executeUpdate();
                }
                con.commit();
                Map<String, Object> r = new LinkedHashMap<>();
                r.put("ok", Boolean.TRUE);
                return r;
            } catch (SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            }
        }
    }

    // =================================================================
    //  admin
    // =================================================================
    public static List<Map<String, Object>> adminCustomers() throws SQLException {
        try (Connection con = DBUtil.requireCon()) {
            return rows(con,
                    "SELECT c.customer_id AS \"customerId\", c.name AS \"name\", c.mobile AS \"mobile\", "
                  + "c.email AS \"email\", TO_CHAR(c.dob,'YYYY-MM-DD') AS \"dob\", c.pan AS \"pan\", "
                  + "a.account_number AS \"account\", TO_CHAR(c.created_at,'YYYY-MM-DD') AS \"joined\" "
                  + "FROM customer c LEFT JOIN account a ON a.customer_id = c.customer_id ORDER BY c.customer_id");
        }
    }

    public static List<Map<String, Object>> adminAccounts() throws SQLException {
        try (Connection con = DBUtil.requireCon()) {
            return rows(con,
                    "SELECT a.account_number AS \"account\", a.customer_id AS \"customerId\", c.name AS \"name\", "
                  + "a.balance AS \"balance\", a.status AS \"status\", TO_CHAR(a.opened_at,'YYYY-MM-DD') AS \"opened\" "
                  + "FROM account a JOIN customer c ON c.customer_id = a.customer_id ORDER BY a.account_number");
        }
    }

    public static List<Map<String, Object>> adminTransactions(String acc, int limit) throws SQLException {
        int n = Math.max(1, Math.min(limit, 200));
        String where = (acc == null || acc.isEmpty()) ? "" : "WHERE account_number = ? ";
        String sql = "SELECT 'TXN' || txn_id AS \"id\", account_number AS \"account\", "
                   + "TO_CHAR(txn_date,'YYYY-MM-DD\"T\"HH24:MI:SS') AS \"txnDate\", txn_type AS \"type\", "
                   + "category AS \"category\", amount AS \"amount\", status AS \"status\" FROM transactions "
                   + where + "ORDER BY txn_id DESC FETCH FIRST " + n + " ROWS ONLY";
        try (Connection con = DBUtil.requireCon()) {
            return where.isEmpty() ? rows(con, sql) : rows(con, sql, acc.toUpperCase());
        }
    }

    public static List<Map<String, Object>> adminSearch(String by, String value) throws SQLException {
        String column;
        String v = value == null ? "" : value.trim();
        switch (by == null ? "" : by) {
            case "id": column = "c.customer_id"; v = v.toUpperCase(); break;
            case "account": column = "a.account_number"; v = v.toUpperCase(); break;
            case "mobile": column = "c.mobile"; break;
            case "email": column = "LOWER(c.email)"; v = v.toLowerCase(); break;
            case "pan": column = "c.pan"; v = v.toUpperCase(); break;
            default: throw new BankException("Choose what to search by.");
        }
        if (v.isEmpty()) {
            throw new BankException("Enter a value to search.");
        }
        try (Connection con = DBUtil.requireCon()) {
            return rows(con,
                    "SELECT c.customer_id AS \"customerId\", c.name AS \"name\", c.mobile AS \"mobile\", "
                  + "c.email AS \"email\", c.address AS \"address\", c.pan AS \"pan\", "
                  + "TO_CHAR(c.dob,'YYYY-MM-DD') AS \"dob\", a.account_number AS \"account\", "
                  + "a.balance AS \"balance\", a.status AS \"status\" "
                  + "FROM customer c JOIN account a ON a.customer_id = c.customer_id WHERE " + column + " = ?", v);
        }
    }

    /** Freeze (needs ACTIVE) or unfreeze (needs FROZEN). */
    public static Map<String, Object> adminSetStatus(Map<String, Object> b) throws SQLException {
        String acc = str(b, "account").toUpperCase();
        String status = str(b, "status").toUpperCase();
        String required;
        if ("FROZEN".equals(status)) {
            required = "ACTIVE";
        } else if ("ACTIVE".equals(status)) {
            required = "FROZEN";
        } else {
            throw new BankException("Invalid status.");
        }
        try (Connection con = DBUtil.requireCon()) {
            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE account SET status = ? WHERE account_number = ? AND status = ?")) {
                ps.setString(1, status);
                ps.setString(2, acc);
                ps.setString(3, required);
                if (ps.executeUpdate() == 1) {
                    Map<String, Object> r = new LinkedHashMap<>();
                    r.put("account", acc);
                    r.put("status", status);
                    return r;
                }
            }
            Map<String, Object> cur = one(con, "SELECT status AS \"status\" FROM account WHERE account_number = ?", acc);
            if (cur == null) {
                throw new BankException(404, "Account not found.");
            }
            throw new BankException("Account is currently " + cur.get("status") + ". Only " + required
                    + " accounts can be set to " + status + ".");
        }
    }

    public static Map<String, Object> adminCloseAccount(Map<String, Object> b) throws SQLException {
        String acc = str(b, "account").toUpperCase();
        try (Connection con = DBUtil.requireCon()) {
            con.setAutoCommit(false);
            try {
                Account a = AccountDAO.lock(con, acc);
                if (a == null) {
                    throw new BankException(404, "Account not found.");
                }
                if ("CLOSED".equals(a.status)) {
                    throw new BankException("Account is already closed.");
                }
                if (a.balance.signum() != 0) {
                    throw new BankException("Cannot close: balance is \u20B9" + a.balance.toPlainString()
                            + ". Balance must be zero.");
                }
                try (PreparedStatement ps = con.prepareStatement("UPDATE account SET status = 'CLOSED' WHERE account_number = ?")) {
                    ps.setString(1, acc);
                    ps.executeUpdate();
                }
                con.commit();
                Map<String, Object> r = new LinkedHashMap<>();
                r.put("account", acc);
                r.put("status", "CLOSED");
                return r;
            } catch (SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            }
        }
    }

    public static Map<String, Object> adminSummary() throws SQLException {
        try (Connection con = DBUtil.requireCon()) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.putAll(one(con,
                    "SELECT (SELECT COUNT(*) FROM customer) AS \"customers\", COUNT(*) AS \"accounts\", "
                  + "COUNT(CASE WHEN status='ACTIVE' THEN 1 END) AS \"active\", "
                  + "COUNT(CASE WHEN status='FROZEN' THEN 1 END) AS \"frozen\", "
                  + "COUNT(CASE WHEN status='CLOSED' THEN 1 END) AS \"closed\", "
                  + "NVL(SUM(CASE WHEN status<>'CLOSED' THEN balance END),0) AS \"totalBalance\" FROM account"));

            Map<String, Object> t = one(con,
                    "SELECT COUNT(CASE WHEN status='SUCCESS' AND NOT (category='TRANSFER' AND txn_type='CREDIT') THEN 1 END) AS \"successful\", "
                  + "COUNT(CASE WHEN status='FAILED' THEN 1 END) AS \"failed\", "
                  + "NVL(SUM(CASE WHEN status='SUCCESS' AND category='DEPOSIT' THEN amount END),0) AS \"deposits\", "
                  + "NVL(SUM(CASE WHEN status='SUCCESS' AND category='WITHDRAW' THEN amount END),0) AS \"withdrawals\", "
                  + "NVL(SUM(CASE WHEN status='SUCCESS' AND category='TRANSFER' AND txn_type='DEBIT' THEN amount END),0) AS \"transfers\" "
                  + "FROM transactions WHERE txn_date >= TRUNC(SYSDATE) AND txn_date < TRUNC(SYSDATE) + 1");
            long ok = ((Number) t.get("successful")).longValue();
            long bad = ((Number) t.get("failed")).longValue();
            Map<String, Object> today = new LinkedHashMap<>(t);
            today.put("total", ok + bad);
            out.put("today", today);

            out.put("daily", rows(con,
                    "SELECT TO_CHAR(TRUNC(txn_date),'YYYY-MM-DD') AS \"day\", "
                  + "NVL(SUM(CASE WHEN category='DEPOSIT' THEN amount END),0) AS \"deposits\", "
                  + "NVL(SUM(CASE WHEN category='WITHDRAW' THEN amount END),0) AS \"withdrawals\", "
                  + "NVL(SUM(CASE WHEN category='TRANSFER' AND txn_type='DEBIT' THEN amount END),0) AS \"transfers\" "
                  + "FROM transactions WHERE status='SUCCESS' AND txn_date >= TRUNC(SYSDATE) - 6 "
                  + "GROUP BY TRUNC(txn_date) ORDER BY TRUNC(txn_date)"));
            return out;
        }
    }
}
