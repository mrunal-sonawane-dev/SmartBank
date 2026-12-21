package com.smartbank.service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import com.smartbank.util.DBUtil;
import com.smartbank.util.Input;
import com.smartbank.util.TablePrinter;

/** Modules 10, 11, 12: admin dashboard, search customer, freeze/unfreeze, daily summary. */
public class AdminService {

    // ---------------- Module 10: admin dashboard ----------------
    public static void dashboard() {
        while (true) {
            System.out.println("\n========== ADMIN DASHBOARD ==========");
            System.out.println("  1. View All Customers");
            System.out.println("  2. Search Customer");
            System.out.println("  3. View All Accounts");
            System.out.println("  4. View All Transactions");
            System.out.println("  5. Search Transactions");
            System.out.println("  6. Freeze Account");
            System.out.println("  7. Unfreeze Account");
            System.out.println("  8. Close Customer Account");
            System.out.println("  9. Daily Transaction Summary");
            System.out.println(" 10. Logout");
            int ch = Input.integer("Enter Choice : ");
            try {
                switch (ch) {
                    case 1: viewAllCustomers(); break;
                    case 2: searchCustomer(); break;
                    case 3: viewAllAccounts(); break;
                    case 4: viewAllTransactions(); break;
                    case 5: searchTransactions(); break;
                    case 6: setStatus("FROZEN", "ACTIVE"); break;
                    case 7: setStatus("ACTIVE", "FROZEN"); break;
                    case 8: closeCustomerAccount(); break;
                    case 9: dailySummary(); break;
                    case 10:
                        System.out.println("  Admin logged out.");
                        return;
                    default:
                        System.out.println("  Invalid choice.");
                }
            } catch (SQLException e) {
                System.out.println("  Database error: " + e.getMessage());
            }
        }
    }

    private static void viewAllCustomers() throws SQLException {
        try (Connection con = DBUtil.requireCon()) {
            TablePrinter.print(con,
                "SELECT customer_id AS \"CUSTOMER ID\", name AS \"NAME\", mobile AS \"MOBILE\", email AS \"EMAIL\", "
              + "TO_CHAR(dob,'DD-MM-YYYY') AS \"DOB\", pan AS \"PAN\" FROM customer ORDER BY customer_id");
        }
    }

    private static void viewAllAccounts() throws SQLException {
        try (Connection con = DBUtil.requireCon()) {
            TablePrinter.print(con,
                "SELECT a.account_number AS \"ACCOUNT\", a.customer_id AS \"CUSTOMER ID\", c.name AS \"NAME\", "
              + "TO_CHAR(a.balance,'FM99,99,99,990.00') AS \"BALANCE\", a.status AS \"STATUS\" "
              + "FROM account a JOIN customer c ON c.customer_id = a.customer_id ORDER BY a.account_number");
        }
    }

    private static void viewAllTransactions() throws SQLException {
        System.out.println("  (showing latest 100)");
        try (Connection con = DBUtil.requireCon()) {
            TablePrinter.print(con, txnSql("") + " ORDER BY txn_id DESC FETCH FIRST 100 ROWS ONLY");
        }
    }

    private static void searchTransactions() throws SQLException {
        String acc = Input.line("Enter Account Number : ").toUpperCase();
        System.out.println("  (showing latest 50)");
        try (Connection con = DBUtil.requireCon()) {
            TablePrinter.print(con, txnSql("WHERE account_number = ?") + " ORDER BY txn_id DESC FETCH FIRST 50 ROWS ONLY", acc);
        }
    }

    private static String txnSql(String where) {
        return "SELECT 'TXN' || txn_id AS \"TXN ID\", account_number AS \"ACCOUNT\", "
             + "TO_CHAR(txn_date,'DD-MM-YY HH24:MI') AS \"DATE\", txn_type AS \"TYPE\", category AS \"CATEGORY\", "
             + "TO_CHAR(amount,'FM99,99,99,990.00') AS \"AMOUNT\", status AS \"STATUS\" FROM transactions " + where;
    }

    // ---------------- Module 11: search customer ----------------
    private static void searchCustomer() throws SQLException {
        System.out.println("\n  Search By:");
        System.out.println("  1. Customer ID\n  2. Account Number\n  3. Mobile Number\n  4. Email\n  5. PAN");
        int ch = Input.integer("Enter Choice : ");
        String column;
        switch (ch) {
            case 1: column = "c.customer_id"; break;
            case 2: column = "a.account_number"; break;
            case 3: column = "c.mobile"; break;
            case 4: column = "LOWER(c.email)"; break;
            case 5: column = "c.pan"; break;
            default:
                System.out.println("  Invalid choice.");
                return;
        }
        String value = Input.line("Enter Value : ");
        if (ch == 4) {
            value = value.toLowerCase();
        } else {
            value = value.toUpperCase();
        }
        String sql = "SELECT c.customer_id, c.name, c.mobile, c.email, c.address, c.pan, a.account_number, a.balance, a.status "
                   + "FROM customer c JOIN account a ON a.customer_id = c.customer_id WHERE " + column + " = ?";
        try (Connection con = DBUtil.requireCon();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, value);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    System.out.println("  Customer not found.");
                    return;
                }
                System.out.println("\n  Customer Found!");
                System.out.println("  ----------------------------------");
                System.out.println("  Customer ID : " + rs.getString(1));
                System.out.println("  Name        : " + rs.getString(2));
                System.out.println("  Mobile      : " + rs.getString(3));
                System.out.println("  Email       : " + rs.getString(4));
                System.out.println("  Address     : " + rs.getString(5));
                System.out.println("  PAN         : " + rs.getString(6));
                System.out.println("  Account     : " + rs.getString(7));
                System.out.println("  Balance     : Rs. " + rs.getBigDecimal(8).toPlainString());
                System.out.println("  Status      : " + rs.getString(9));
            }
        }
    }

    // ---------------- Module 12: freeze / unfreeze ----------------
    private static void setStatus(String newStatus, String requiredCurrent) throws SQLException {
        String acc = Input.line("Enter Account Number : ").toUpperCase();
        try (Connection con = DBUtil.requireCon()) {
            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE account SET status = ? WHERE account_number = ? AND status = ?")) {
                ps.setString(1, newStatus);
                ps.setString(2, acc);
                ps.setString(3, requiredCurrent);
                if (ps.executeUpdate() == 1) {
                    System.out.println("  Account " + acc + " is now " + newStatus + ".");
                    return;
                }
            }
            String current = currentStatus(con, acc);
            if (current == null) {
                System.out.println("  Account not found.");
            } else {
                System.out.println("  No change: account " + acc + " is currently " + current
                        + " (only " + requiredCurrent + " accounts can be set to " + newStatus + ").");
            }
        }
    }

    private static void closeCustomerAccount() throws SQLException {
        String acc = Input.line("Enter Account Number to close : ").toUpperCase();
        try (Connection con = DBUtil.requireCon()) {
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT balance, status FROM account WHERE account_number = ?")) {
                ps.setString(1, acc);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        System.out.println("  Account not found.");
                        return;
                    }
                    if ("CLOSED".equals(rs.getString(2))) {
                        System.out.println("  Account is already closed.");
                        return;
                    }
                    if (rs.getBigDecimal(1).signum() != 0) {
                        System.out.println("  Cannot close: balance is Rs. " + rs.getBigDecimal(1).toPlainString()
                                + ". Balance must be zero.");
                        return;
                    }
                }
            }
            if (!Input.confirm("Close account " + acc + "?")) {
                System.out.println("  Cancelled.");
                return;
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE account SET status = 'CLOSED' WHERE account_number = ? AND balance = 0")) {
                ps.setString(1, acc);
                System.out.println(ps.executeUpdate() == 1 ? "  Account closed." : "  Could not close the account (balance changed).");
            }
        }
    }

    private static String currentStatus(Connection con, String acc) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("SELECT status FROM account WHERE account_number = ?")) {
            ps.setString(1, acc);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    // ---------------- Module 12: daily summary ----------------
    private static void dailySummary() throws SQLException {
        String sql =
            "SELECT "
          + " COUNT(CASE WHEN status='SUCCESS' AND NOT (category='TRANSFER' AND txn_type='CREDIT') THEN 1 END) total, "
          + " NVL(SUM(CASE WHEN status='SUCCESS' AND category='DEPOSIT'  THEN amount END),0) deposits, "
          + " NVL(SUM(CASE WHEN status='SUCCESS' AND category='WITHDRAW' THEN amount END),0) withdrawals, "
          + " NVL(SUM(CASE WHEN status='SUCCESS' AND category='TRANSFER' AND txn_type='DEBIT' THEN amount END),0) transfers, "
          + " COUNT(CASE WHEN status='SUCCESS' AND NOT (category='TRANSFER' AND txn_type='CREDIT') THEN 1 END) ok, "
          + " COUNT(CASE WHEN status='FAILED' THEN 1 END) failed "
          + "FROM transactions WHERE txn_date >= TRUNC(SYSDATE) AND txn_date < TRUNC(SYSDATE) + 1";
        try (Connection con = DBUtil.requireCon();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            System.out.println("\n----- DAILY TRANSACTION SUMMARY (today) -----");
            System.out.println("  Total Transactions : " + rs.getInt("total"));
            System.out.println("  Total Deposits     : Rs. " + rs.getBigDecimal("deposits").toPlainString());
            System.out.println("  Total Withdrawals  : Rs. " + rs.getBigDecimal("withdrawals").toPlainString());
            System.out.println("  Total Transfers    : Rs. " + rs.getBigDecimal("transfers").toPlainString());
            System.out.println("  Successful         : " + rs.getInt("ok"));
            System.out.println("  Failed             : " + rs.getInt("failed"));
        }
    }
}
