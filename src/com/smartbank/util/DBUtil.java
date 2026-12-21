
package com.smartbank.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class DBUtil {

    static String driver = "oracle.jdbc.OracleDriver";

    static String DBurl = System.getenv("SMARTBANK_DB_URL");
    static String DBname = System.getenv("SMARTBANK_DB_USER");
    static String dBpwd = System.getenv("SMARTBANK_DB_PASSWORD");

    public static Connection getCon() {
        Connection con = null;
        try {
            if (DBurl == null || DBname == null || dBpwd == null) {
                throw new SQLException("Database environment variables are missing.");
            }

            Class.forName(driver);
            con = DriverManager.getConnection(DBurl, DBname, dBpwd);

        } catch (Exception e) {
            e.printStackTrace();
        }
        return con;
    }

    public static Connection requireCon() throws SQLException {
        Connection con = getCon();
        if (con == null) {
            throw new SQLException("Could not connect to the database. Check configuration.");
        }
        return con;
    }

    public static long nextVal(Connection con, String sequence)
            throws SQLException {

        try (PreparedStatement ps = con.prepareStatement(
                "SELECT " + sequence + ".NEXTVAL FROM dual");
             ResultSet rs = ps.executeQuery()) {

            rs.next();
            return rs.getLong(1);
        }
    }
}
