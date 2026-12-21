package com.smartbank.util;

import java.math.BigDecimal;
import java.util.Scanner;
import java.util.function.Predicate;

/** Console input helpers with re-prompting on invalid data. */
public class Input {

    private static final Scanner sc = new Scanner(System.in);

    public static String line(String prompt) {
        System.out.print(prompt);
        if (!sc.hasNextLine()) {
            throw new IllegalStateException("Input closed");
        }
        return sc.nextLine().trim();
    }

    public static int integer(String prompt) {
        while (true) {
            String s = line(prompt);
            try {
                return Integer.parseInt(s);
            } catch (NumberFormatException e) {
                System.out.println("  Please enter a valid number.");
            }
        }
    }

    /** Positive amount with at most 2 decimals. */
    public static BigDecimal amount(String prompt) {
        while (true) {
            String s = line(prompt);
            try {
                BigDecimal b = new BigDecimal(s);
                if (b.signum() <= 0) {
                    System.out.println("  Amount must be greater than zero.");
                } else if (b.scale() > 2) {
                    System.out.println("  Maximum 2 decimal places allowed.");
                } else if (b.compareTo(new BigDecimal("10000000")) > 0) {
                    System.out.println("  Amount too large (max 1,00,00,000 per transaction).");
                } else {
                    return b.setScale(2);
                }
            } catch (NumberFormatException e) {
                System.out.println("  Please enter a valid amount.");
            }
        }
    }

    public static String validated(String prompt, Predicate<String> ok, String error) {
        while (true) {
            String s = line(prompt);
            if (ok.test(s)) {
                return s;
            }
            System.out.println("  " + error);
        }
    }

    public static boolean confirm(String prompt) {
        String s = line(prompt + " (Y/N): ");
        return s.equalsIgnoreCase("Y") || s.equalsIgnoreCase("YES");
    }
}
