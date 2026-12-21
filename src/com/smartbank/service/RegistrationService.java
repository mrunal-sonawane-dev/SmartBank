package com.smartbank.service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

import com.smartbank.dao.TransactionDAO;
import com.smartbank.util.DBUtil;
import com.smartbank.util.Fmt;
import com.smartbank.util.Input;
import com.smartbank.util.Security;
import com.smartbank.util.Validator;

/** Module 2 - Customer Registration. */
public class RegistrationService {

    private static final BigDecimal MIN_DEPOSIT = new BigDecimal("500.00");

    public static void register() throws SQLException {
        System.out.println("\n========== CUSTOMER REGISTRATION ==========");

        String name = Input.validated("Name                 : ", Validator::isName,
                "Name must be 2-60 characters (letters, space, dot).");
        String dob = Input.validated("Date of Birth (dd-MM-yyyy): ", Validator::isAdultDob,
                "Invalid date, or you must be at least 18 years old.");
        String mobile = Input.validated("Mobile Number        : ", Validator::isMobile,
                "Mobile must be 10 digits starting with 6-9.");
        String email = Input.validated("Email                : ", Validator::isEmail,
                "Invalid email address.");
        String address = Input.validated("Address              : ", Validator::isAddress,
                "Address must be 5-200 characters.");
        String aadhaar = Input.validated("Aadhaar Number (12 digits): ", Validator::isAadhaar,
                "Aadhaar must be exactly 12 digits.");
        String pan = Input.validated("PAN Number (ABCDE1234F): ", Validator::isPan,
                "Invalid PAN format.").toUpperCase();

        String pin;
        while (true) {
            pin = Input.validated("Set 4-digit PIN      : ", Validator::isPin, "PIN must be exactly 4 digits.");
            String again = Input.line("Confirm PIN          : ");
            if (pin.equals(again)) {
                break;
            }
            System.out.println("  PINs do not match. Try again.");
        }

        BigDecimal deposit;
        while (true) {
            deposit = Input.amount("Initial Deposit (min Rs. 500): ");
            if (deposit.compareTo(MIN_DEPOSIT) >= 0) {
                break;
            }
            System.out.println("  Minimum initial deposit is Rs. 500.");
        }

        try (Connection con = DBUtil.requireCon()) {
            // duplicate check
            if (exists(con, "mobile", mobile)) { System.out.println("\n  Registration failed: mobile number already registered."); return; }
            if (exists(con, "email", email))   { System.out.println("\n  Registration failed: email already registered."); return; }
            if (exists(con, "aadhaar", aadhaar)) { System.out.println("\n  Registration failed: Aadhaar already registered."); return; }
            if (exists(con, "pan", pan))       { System.out.println("\n  Registration failed: PAN already registered."); return; }

            con.setAutoCommit(false);
            try {
                String customerId = "CUST" + DBUtil.nextVal(con, "seq_customer");
                String accountNo = "SB" + DBUtil.nextVal(con, "seq_account");

                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO customer (customer_id, name, dob, mobile, email, address, aadhaar, pan) "
                      + "VALUES (?,?,?,?,?,?,?,?)")) {
                    ps.setString(1, customerId);
                    ps.setString(2, name);
                    ps.setDate(3, Date.valueOf(LocalDate.parse(dob, Validator.DOB_FORMAT)));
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

                System.out.println("\n  Registration Successful!");
                System.out.println("  --------------------------------------");
                System.out.println("  Customer ID    : " + customerId);
                System.out.println("  Account Number : " + accountNo);
                System.out.println("  Balance        : " + Fmt.money(deposit));
                System.out.println("  Transaction ID : " + Fmt.txnId(txn));
                System.out.println("  Please remember your Account Number and PIN for login.");
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        }
    }

    private static boolean exists(Connection con, String column, String value) throws SQLException {
        // column is always one of our own constants, never user input
        try (PreparedStatement ps = con.prepareStatement("SELECT COUNT(*) FROM customer WHERE " + column + " = ?")) {
            ps.setString(1, value);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }
}
