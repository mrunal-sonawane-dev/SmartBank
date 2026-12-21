package com.smartbank.util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Prints any SQL query result as an aligned console table. */
public class TablePrinter {

    public static void print(Connection con, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData md = rs.getMetaData();
                int n = md.getColumnCount();
                String[] head = new String[n];
                int[] w = new int[n];
                for (int i = 0; i < n; i++) {
                    head[i] = md.getColumnLabel(i + 1);
                    w[i] = head[i].length();
                }
                List<String[]> rows = new ArrayList<>();
                while (rs.next()) {
                    String[] r = new String[n];
                    for (int i = 0; i < n; i++) {
                        String v = rs.getString(i + 1);
                        r[i] = v == null ? "-" : v;
                        w[i] = Math.max(w[i], r[i].length());
                    }
                    rows.add(r);
                }
                if (rows.isEmpty()) {
                    System.out.println("  No records found.");
                    return;
                }
                StringBuilder sep = new StringBuilder("+");
                for (int i = 0; i < n; i++) {
                    sep.append("-".repeat(w[i] + 2)).append("+");
                }
                System.out.println(sep);
                printRow(head, w);
                System.out.println(sep);
                for (String[] r : rows) {
                    printRow(r, w);
                }
                System.out.println(sep);
                System.out.println("  " + rows.size() + " row(s)");
            }
        }
    }

    private static void printRow(String[] cells, int[] w) {
        StringBuilder sb = new StringBuilder("|");
        for (int i = 0; i < cells.length; i++) {
            sb.append(' ').append(String.format("%-" + w[i] + "s", cells[i])).append(" |");
        }
        System.out.println(sb);
    }
}
