package com.smartbank.service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import com.smartbank.dao.AccountDAO;
import com.smartbank.dao.AccountDAO.Account;
import com.smartbank.dao.TransactionDAO;
import com.smartbank.util.DBUtil;
import com.smartbank.util.Fmt;
import com.smartbank.util.Input;
import com.smartbank.util.Security;
import com.smartbank.util.TablePrinter;
import com.smartbank.util.Validator;

/** Modules 4 - 9: everything a logged-in customer can do. */
public class CustomerService {

    private final String acc;

    public CustomerService(String accountNumber) {
        this.acc = accountNumber;
    }

    // ---------------- Module 4: dashboard ----------------
    public void dashboard() {
        while (true) {
            System.out.println("\n========== CUSTOMER DASHBOARD ==========");
            System.out.println("  Account : " + acc);
            System.out.println("  1. Check Account Balance");
            System.out.println("  2. Deposit Money");
            System.out.println("  3. Withdraw Money");
            System.out.println("  4. Transfer Money");
            System.out.println("  5. Mini Statement");
            System.out.println("  6. Change PIN");
            System.out.println("  7. Update Profile");
            System.out.println("  8. Close Account");
            System.out.println("  9. Logout");
            int ch = Input.integer("Enter Choice : ");
            try {
                switch (ch) {
                    case 1: checkBalance(); break;
                    case 2: deposit(); break;
                    case 3: withdraw(); break;
                    case 4: transfer(); break;
                    case 5: miniStatement(); break;
                    case 6: changePin(); break;
                    case 7: updateProfile(); break;
                    case 8:
                        if (closeAccount()) {
                            return;
                        }
                        break;
                    case 9:
                        System.out.println("  Logged out successfully.");
                        return;
                    default:
                        System.out.println("  Invalid choice.");
                }
            } catch (SQLException e) {
                System.out.println("  Database error: " + e.getMessage());
            }
        }
    }

    // ---------------- Check balance ----------------
    private void checkBalance() throws SQLException {
        String sql = "SELECT c.name, a.account_number, a.balance, a.status "
                   + "FROM account a JOIN customer c ON c.customer_id = a.customer_id WHERE a.account_number = ?";
        try (Connection con = DBUtil.requireCon();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, acc);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    System.out.println("\n  Name            : " + rs.getString(1));
                    System.out.println("  Account Number  : " + rs.getString(2));
                    System.out.println("  Available Balance: " + Fmt.money(rs.getBigDecimal(3)));
                    System.out.println("  Status          : " + rs.getString(4));
                }
            }
        }
    }

    // ---------------- Module 5: deposit ----------------
    private void deposit() throws SQLException {
        System.out.println("\n----- DEPOSIT MONEY -----");
        BigDecimal amt = Input.amount("Enter amount to deposit : ");
        try (Connection con = DBUtil.requireCon()) {
            con.setAutoCommit(false);
            try {
                Account a = AccountDAO.lock(con, acc);
                if (a == null || !a.isActive()) {
                    con.rollback();
                    System.out.println("  Account is not active.");
                    return;
                }
                BigDecimal newBal = a.balance.add(amt);
                AccountDAO.setBalance(con, acc, newBal);
                long id = TransactionDAO.record(con, acc, "CREDIT", "DEPOSIT", amt, newBal, "Cash deposit", "SUCCESS");
                con.commit();
                System.out.println("\n  Deposit Successful!");
                System.out.println("  Amount         : " + Fmt.money(amt));
                System.out.println("  New Balance    : " + Fmt.money(newBal));
                System.out.println("  Transaction ID : " + Fmt.txnId(id));
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        }
    }

    // ---------------- Module 6: withdraw ----------------
    private void withdraw() throws SQLException {
        System.out.println("\n----- WITHDRAW MONEY -----");
        BigDecimal amt = Input.amount("Enter amount to withdraw : ");
        try (Connection con = DBUtil.requireCon()) {
            con.setAutoCommit(false);
            try {
                Account a = AccountDAO.lock(con, acc);
                if (a == null || !a.isActive()) {
                    con.rollback();
                    System.out.println("  Account is not active.");
                    return;
                }
                if (a.balance.compareTo(amt) < 0) {
                    TransactionDAO.record(con, acc, "DEBIT", "WITHDRAW", amt, a.balance,
                            "Failed withdrawal - insufficient balance", "FAILED");
                    con.commit();
                    System.out.println("\n  Insufficient Balance! Transaction Failed.");
                    System.out.println("  Available Balance: " + Fmt.money(a.balance));
                    return;
                }
                BigDecimal newBal = a.balance.subtract(amt);
                AccountDAO.setBalance(con, acc, newBal);
                long id = TransactionDAO.record(con, acc, "DEBIT", "WITHDRAW", amt, newBal, "Cash withdrawal", "SUCCESS");
                con.commit();
                System.out.println("\n  Withdrawal Successful!");
                System.out.println("  Amount         : " + Fmt.money(amt));
                System.out.println("  New Balance    : " + Fmt.money(newBal));
                System.out.println("  Transaction ID : " + Fmt.txnId(id));
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        }
    }

    // ---------------- Module 7: fund transfer ----------------
    private void transfer() throws SQLException {
        System.out.println("\n----- FUND TRANSFER -----");
        String to = Input.line("Receiver Account Number : ").toUpperCase();
        if (to.equals(acc)) {
            System.out.println("  You cannot transfer money to your own account.");
            return;
        }
        BigDecimal amt = Input.amount("Amount : ");

        try (Connection con = DBUtil.requireCon()) {
            con.setAutoCommit(false);                       // setAutoCommit(false)
            try {
                // lock both rows in the same order everywhere -> no deadlocks
                String first = acc.compareTo(to) < 0 ? acc : to;
                String second = first.equals(acc) ? to : acc;
                Account a1 = AccountDAO.lock(con, first);
                Account a2 = AccountDAO.lock(con, second);
                Account sender = first.equals(acc) ? a1 : a2;
                Account receiver = first.equals(acc) ? a2 : a1;

                if (sender == null || !sender.isActive()) {
                    con.rollback();
                    System.out.println("  Your account is not active.");
                    return;
                }
                if (receiver == null) {                     // 1. validate sender & receiver
                    con.rollback();
                    System.out.println("  Receiver account not found.");
                    return;
                }
                if (!receiver.isActive()) {
                    con.rollback();
                    System.out.println("  Receiver account is " + receiver.status + ". Transfer not possible.");
                    return;
                }
                if (sender.balance.compareTo(amt) < 0) {    // 2. check balance
                    TransactionDAO.record(con, acc, "DEBIT", "TRANSFER", amt, sender.balance,
                            "Failed transfer to " + to + " - insufficient balance", "FAILED");
                    con.commit();
                    System.out.println("\n  Insufficient Balance! Transfer Failed.");
                    System.out.println("  Available Balance: " + Fmt.money(sender.balance));
                    return;
                }
                BigDecimal senderNew = sender.balance.subtract(amt);
                BigDecimal receiverNew = receiver.balance.add(amt);
                AccountDAO.setBalance(con, acc, senderNew);   // 3. debit sender
                AccountDAO.setBalance(con, to, receiverNew);  // 4. credit receiver
                long id = TransactionDAO.record(con, acc, "DEBIT", "TRANSFER", amt, senderNew,
                        "Transfer to " + to, "SUCCESS");      // 5. insert transaction records
                TransactionDAO.record(con, to, "CREDIT", "TRANSFER", amt, receiverNew,
                        "Transfer from " + acc, "SUCCESS");
                con.commit();                                  // 6. commit
                System.out.println("\n  Transfer Successful!");
                System.out.println("  From           : " + acc);
                System.out.println("  To             : " + to);
                System.out.println("  Amount         : " + Fmt.money(amt));
                System.out.println("  New Balance    : " + Fmt.money(senderNew));
                System.out.println("  Txn ID         : " + Fmt.txnId(id));
            } catch (SQLException e) {
                con.rollback();                                // or rollback
                throw e;
            }
        }
    }

    // ---------------- Module 8: mini statement ----------------
    private void miniStatement() throws SQLException {
        System.out.println("\n----- MINI STATEMENT (last 10 transactions) -----");
        String sql = "SELECT 'TXN' || txn_id AS \"TXN ID\", "
                   + "TO_CHAR(txn_date, 'DD-MM-YY HH24:MI') AS \"DATE\", "
                   + "txn_type AS \"TYPE\", category AS \"CATEGORY\", "
                   + "TO_CHAR(amount, 'FM99,99,99,990.00') AS \"AMOUNT\", "
                   + "TO_CHAR(balance_after, 'FM99,99,99,990.00') AS \"BALANCE\" "
                   + "FROM transactions WHERE account_number = ? AND status = 'SUCCESS' "
                   + "ORDER BY txn_id DESC FETCH FIRST 10 ROWS ONLY";
        try (Connection con = DBUtil.requireCon()) {
            TablePrinter.print(con, sql, acc);
        }
    }

    // ---------------- Module 9: change PIN ----------------
    private void changePin() throws SQLException {
        System.out.println("\n----- CHANGE PIN -----");
        String oldPin = Input.line("Old PIN     : ");
        String newPin = Input.line("New PIN     : ");
        String confirm = Input.line("Confirm PIN : ");

        try (Connection con = DBUtil.requireCon()) {
            if (!pinMatches(con, oldPin)) {
                System.out.println("  Old PIN is incorrect.");
                return;
            }
            if (!newPin.equals(confirm)) {
                System.out.println("  New PIN and Confirm PIN do not match.");
                return;
            }
            if (!Validator.isPin(newPin)) {
                System.out.println("  New PIN must be exactly 4 digits.");
                return;
            }
            if (newPin.equals(oldPin)) {
                System.out.println("  New PIN must be different from the old PIN.");
                return;
            }
            try (PreparedStatement ps = con.prepareStatement("UPDATE account SET pin_hash = ? WHERE account_number = ?")) {
                ps.setString(1, Security.hash(newPin));
                ps.setString(2, acc);
                ps.executeUpdate();
            }
            System.out.println("  PIN changed successfully!");
        }
    }

    private boolean pinMatches(Connection con, String pin) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT 1 FROM account WHERE account_number = ? AND pin_hash = ?")) {
            ps.setString(1, acc);
            ps.setString(2, Security.hash(pin));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    // ---------------- Update profile ----------------
    private void updateProfile() throws SQLException {
        try (Connection con = DBUtil.requireCon()) {
            String customerId;
            String selectSql = "SELECT c.customer_id, c.name, c.mobile, c.email, c.address "
                             + "FROM customer c JOIN account a ON a.customer_id = c.customer_id WHERE a.account_number = ?";
            try (PreparedStatement ps = con.prepareStatement(selectSql)) {
                ps.setString(1, acc);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    customerId = rs.getString(1);
                    System.out.println("\n----- UPDATE PROFILE -----");
                    System.out.println("  Name    : " + rs.getString(2) + "  (cannot be changed online)");
                    System.out.println("  Mobile  : " + rs.getString(3));
                    System.out.println("  Email   : " + rs.getString(4));
                    System.out.println("  Address : " + rs.getString(5));
                }
            }
            System.out.println("\n  1. Update Mobile\n  2. Update Email\n  3. Update Address\n  4. Back");
            int ch = Input.integer("Enter Choice : ");
            String column;
            String value;
            switch (ch) {
                case 1:
                    column = "mobile";
                    value = Input.validated("New Mobile : ", Validator::isMobile, "Mobile must be 10 digits starting with 6-9.");
                    break;
                case 2:
                    column = "email";
                    value = Input.validated("New Email : ", Validator::isEmail, "Invalid email address.");
                    break;
                case 3:
                    column = "address";
                    value = Input.validated("New Address : ", Validator::isAddress, "Address must be 5-200 characters.");
                    break;
                default:
                    return;
            }
            if (!column.equals("address")) {
                try (PreparedStatement ps = con.prepareStatement(
                        "SELECT COUNT(*) FROM customer WHERE " + column + " = ? AND customer_id <> ?")) {
                    ps.setString(1, value);
                    ps.setString(2, customerId);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        if (rs.getInt(1) > 0) {
                            System.out.println("  That " + column + " is already registered with another customer.");
                            return;
                        }
                    }
                }
            }
            try (PreparedStatement ps = con.prepareStatement("UPDATE customer SET " + column + " = ? WHERE customer_id = ?")) {
                ps.setString(1, value);
                ps.setString(2, customerId);
                ps.executeUpdate();
            }
            System.out.println("  Profile updated successfully!");
        }
    }

    // ---------------- Close account ----------------
    /** @return true if the account was closed (customer must be logged out) */
    private boolean closeAccount() throws SQLException {
        System.out.println("\n----- CLOSE ACCOUNT -----");
        try (Connection con = DBUtil.requireCon()) {
            con.setAutoCommit(false);
            try {
                Account a = AccountDAO.lock(con, acc);
                if (a == null || a.balance.signum() != 0) {
                    con.rollback();
                    System.out.println("  Balance must be Rs. 0.00 to close the account."
                            + (a == null ? "" : " Current balance: " + Fmt.money(a.balance) + ". Please withdraw or transfer it first."));
                    return false;
                }
                String pin = Input.line("Enter PIN to confirm : ");
                if (!pinMatches(con, pin)) {
                    con.rollback();
                    System.out.println("  Incorrect PIN.");
                    return false;
                }
                if (!Input.confirm("This cannot be undone. Close account " + acc + "?")) {
                    con.rollback();
                    System.out.println("  Cancelled.");
                    return false;
                }
                try (PreparedStatement ps = con.prepareStatement("UPDATE account SET status = 'CLOSED' WHERE account_number = ?")) {
                    ps.setString(1, acc);
                    ps.executeUpdate();
                }
                con.commit();
                System.out.println("  Your account has been closed. Logging out.");
                return true;
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        }
    }
}
