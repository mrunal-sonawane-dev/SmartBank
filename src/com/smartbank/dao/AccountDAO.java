package com.smartbank.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class AccountDAO {

    public static class Account {
        public final String number;
        public final BigDecimal balance;
        public final String status;

        Account(String number, BigDecimal balance, String status) {
            this.number = number;
            this.balance = balance;
            this.status = status;
        }

        public boolean isActive() {
            return "ACTIVE".equals(status);
        }
    }

    /** Reads the account and locks the row until commit/rollback. Returns null if not found. */
    public static Account lock(Connection con, String acc) throws SQLException {
        String sql = "SELECT account_number, balance, status FROM account WHERE account_number = ? FOR UPDATE";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, acc);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new Account(rs.getString(1), rs.getBigDecimal(2), rs.getString(3));
                }
                return null;
            }
        }
    }

    public static void setBalance(Connection con, String acc, BigDecimal newBalance) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("UPDATE account SET balance = ? WHERE account_number = ?")) {
            ps.setBigDecimal(1, newBalance);
            ps.setString(2, acc);
            ps.executeUpdate();
        }
    }
}
