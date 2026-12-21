package com.smartbank.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import com.smartbank.util.DBUtil;

public class TransactionDAO {

    /**
     * Inserts a transaction record (does NOT commit - caller controls the transaction).
     * @return the new transaction id number
     */
    public static long record(Connection con, String acc, String type, String category,
                              BigDecimal amount, BigDecimal balanceAfter, String description,
                              String status) throws SQLException {
        long id = DBUtil.nextVal(con, "seq_txn");
        String sql = "INSERT INTO transactions (txn_id, account_number, txn_type, category, amount, "
                   + "balance_after, description, status) VALUES (?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setString(2, acc);
            ps.setString(3, type);
            ps.setString(4, category);
            ps.setBigDecimal(5, amount);
            ps.setBigDecimal(6, balanceAfter);
            ps.setString(7, description);
            ps.setString(8, status);
            ps.executeUpdate();
        }
        return id;
    }
}
