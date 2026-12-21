package com.smartbank.service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import com.smartbank.util.DBUtil;
import com.smartbank.util.Input;
import com.smartbank.util.Security;

/** Module 3 (customer login) and Module 10 (admin login). */
public class AuthService {

    private static final int MAX_ATTEMPTS = 3;

    /** @return the account number on success, otherwise null */
    public static String customerLogin() throws SQLException {
        System.out.println("\n========== CUSTOMER LOGIN ==========");
        try (Connection con = DBUtil.requireCon()) {
            for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
                String acc = Input.line("Account Number : ").toUpperCase();
                String pin = Input.line("PIN            : ");

                String sql = "SELECT status FROM account WHERE account_number = ? AND pin_hash = ?";
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setString(1, acc);
                    ps.setString(2, Security.hash(pin));
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            String status = rs.getString(1);
                            if (!"ACTIVE".equals(status)) {
                                System.out.println("\n  Your account is " + status + ". Please contact the bank/admin.");
                                return null;
                            }
                            return acc;
                        }
                    }
                }
                System.out.println("  Invalid Credentials! (" + (MAX_ATTEMPTS - attempt) + " attempt(s) left)");
            }
            System.out.println("  Too many failed attempts. Returning to main menu.");
            return null;
        }
    }

    public static boolean adminLogin() throws SQLException {
        System.out.println("\n========== ADMIN LOGIN ==========");
        try (Connection con = DBUtil.requireCon()) {
            for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
                String user = Input.line("Username : ");
                String pass = Input.line("Password : ");
                String sql = "SELECT 1 FROM admin_user WHERE username = ? AND password_hash = ?";
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setString(1, user);
                    ps.setString(2, Security.hash(pass));
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            return true;
                        }
                    }
                }
                System.out.println("  Invalid Credentials! (" + (MAX_ATTEMPTS - attempt) + " attempt(s) left)");
            }
            System.out.println("  Too many failed attempts. Returning to main menu.");
            return false;
        }
    }
}
