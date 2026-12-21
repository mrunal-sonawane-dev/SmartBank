package com.smartbank.main;

import java.sql.SQLException;

import com.smartbank.service.AdminService;
import com.smartbank.service.AuthService;
import com.smartbank.service.CustomerService;
import com.smartbank.service.RegistrationService;
import com.smartbank.util.Input;

/** Module 1 - System Overview: console entry point. */
public class Main {

    public static void main(String[] args) {
        System.out.println("=============================================");
        System.out.println("   SmartBank - Console Banking System");
        System.out.println("=============================================");
        try {
            while (true) {
                System.out.println("\n========== CONSOLE MENU ==========");
                System.out.println("  1. Customer Registration");
                System.out.println("  2. Customer Login");
                System.out.println("  3. Admin Login");
                System.out.println("  4. Exit");
                int choice = Input.integer("Enter Choice : ");
                try {
                    switch (choice) {
                        case 1:
                            RegistrationService.register();
                            break;
                        case 2:
                            String acc = AuthService.customerLogin();
                            if (acc != null) {
                                System.out.println("\n  Login successful. Welcome!");
                                new CustomerService(acc).dashboard();
                            }
                            break;
                        case 3:
                            if (AuthService.adminLogin()) {
                                System.out.println("\n  Admin login successful.");
                                AdminService.dashboard();
                            }
                            break;
                        case 4:
                            System.out.println("\n  Thank you for using SmartBank. Goodbye!");
                            return;
                        default:
                            System.out.println("  Invalid choice. Please enter 1-4.");
                    }
                } catch (SQLException e) {
                    System.out.println("  Database error: " + e.getMessage());
                }
            }
        } catch (IllegalStateException e) {
            System.out.println("\n  Input closed. Exiting.");
        }
    }
}
