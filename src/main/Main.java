package main;

import config.config;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Scanner;
import java.util.ArrayList;
import java.util.List;

public class Main {

    // Use a single, static Scanner
    static Scanner sc = new Scanner(System.in);

    // =============================================================
    // ADMIN & UTILITY METHODS
    // =============================================================

    public static void createDefaultAdmin() {
        // Use a single connection for check and insert
        try (Connection conn = config.connectDB();
             PreparedStatement check = conn.prepareStatement("SELECT * FROM tble_user WHERE Type = 'Admin'");
             ResultSet rs = check.executeQuery()) {

            if (!rs.next()) {
                String sql = "INSERT INTO tble_user (Name, Email, Pass, Type, Status) VALUES (?, ?, ?, ?, ?)";
                try (PreparedStatement insert = conn.prepareStatement(sql)) {
                    insert.setString(1, "Administrator");
                    insert.setString(2, "admin@gmail.com");

                    // --- Use the static hashPassword method from config ---
                    String hashedPass = config.hashPassword("admin123");
                    insert.setString(3, hashedPass);
                    // -----------------------------------------------------

                    insert.setString(4, "Admin");
                    insert.setString(5, "Approved");
                    insert.executeUpdate();
                    System.out.println("✅ Default admin created and hashed: admin@gmail.com / admin123");
                }
            }
        } catch (SQLException e) {
            System.out.println("Error creating admin: " + e.getMessage());
        }
    }

    /**
     * Print users in a clean aligned format (Admin use)
     */
    public static void viewUsers() {
        String Query = "SELECT user_id, name, email, type, status FROM tble_user";
        try (Connection conn = config.connectDB();
             PreparedStatement pstmt = conn.prepareStatement(Query);
             ResultSet rs = pstmt.executeQuery()) {

            System.out.printf("%-5s %-20s %-30s %-10s %-10s\n", "ID", "Name", "Email", "Type", "Status");
            System.out.println("-------------------------------------------------------------------------------------");

            boolean found = false;
            while (rs.next()) {
                found = true;
                System.out.printf("%-5d %-20s %-30s %-10s %-10s\n",
                        rs.getInt("user_id"),
                        rs.getString("name"),
                        rs.getString("email"),
                        rs.getString("type"),
                        rs.getString("status"));
            }

            if (!found) System.out.println("No users found.");

        } catch (SQLException e) {
            System.out.println("Error fetching users: " + e.getMessage());
        }
    }

    public static void approveDrivers() {
        System.out.println("\n--- PENDING DRIVERS ---");
        boolean hasPending = false;
        int driverIdToApprove = -1;

        // Use a single connection for the entire operation
        try (Connection conn = config.connectDB()) {

            // 1. READ/FETCH PENDING DRIVERS
            try (PreparedStatement pstmtRead = conn.prepareStatement("SELECT user_id, name, email FROM tble_user WHERE type = 'Driver' AND status = 'Pending'");
                 ResultSet rs = pstmtRead.executeQuery()) {

                System.out.println("ID | Name | Email");
                System.out.println("-------------------------------------------------------");

                while (rs.next()) {
                    hasPending = true;
                    System.out.println("ID: " + rs.getInt("user_id") + " | Name: " + rs.getString("name") + " | Email: " + rs.getString("email"));
                }
            }

            if (!hasPending) {
                System.out.println("No pending drivers for approval.");
                return;
            }

            // 2. GET INPUT
            System.out.print("\nEnter the ID of the driver to approve: ");
            while (!sc.hasNextInt()) {
                System.out.println("Invalid input. Please enter a number.");
                sc.next();
            }
            driverIdToApprove = sc.nextInt();
            sc.nextLine();

            // 3. UPDATE STATUS
            try (PreparedStatement pstmtUpdate = conn.prepareStatement("UPDATE tble_user SET status = 'Approved' WHERE user_id = ? AND status = 'Pending'")) {

                pstmtUpdate.setInt(1, driverIdToApprove);
                int rows = pstmtUpdate.executeUpdate();

                if (rows > 0) {
                    System.out.println("✅ Driver approved successfully!");
                } else {
                    System.out.println("❌ Update failed. Invalid ID, or driver status was not 'Pending'.");
                }
            }

        } catch (SQLException e) {
            System.out.println("Error processing driver approval: " + e.getMessage());
        }
    }

    public static void banDriver() {
        System.out.println("\n--- APPROVED DRIVERS ---");
        boolean hasDrivers = false;
        int driverIdToBan = -1;

        // Use a single connection for the entire operation
        try (Connection conn = config.connectDB()) {

            // 1. READ/FETCH APPROVED DRIVERS
            try (PreparedStatement pstmtRead = conn.prepareStatement("SELECT user_id, name, email FROM tble_user WHERE type = 'Driver' AND status = 'Approved'");
                 ResultSet rs = pstmtRead.executeQuery()) {

                System.out.println("ID | Name | Email");
                System.out.println("-------------------------------------------------------");

                while (rs.next()) {
                    hasDrivers = true;
                    System.out.println("ID: " + rs.getInt("user_id") + " | Name: " + rs.getString("name") + " | Email: " + rs.getString("email"));
                }
            }

            if (!hasDrivers) {
                System.out.println("No approved drivers found.");
                return;
            }

            // 2. GET INPUT
            System.out.print("\nEnter the ID of the driver to ban/remove: ");
            while (!sc.hasNextInt()) {
                System.out.println("Invalid input.");
                sc.next();
            }
            driverIdToBan = sc.nextInt();
            sc.nextLine();

            // 3. UPDATE STATUS
            try (PreparedStatement pstmtUpdate = conn.prepareStatement("UPDATE tble_user SET status = 'Banned' WHERE user_id = ? AND type = 'Driver' AND status = 'Approved'")) {

                pstmtUpdate.setInt(1, driverIdToBan);
                int rows = pstmtUpdate.executeUpdate();

                if (rows > 0) {
                    System.out.println("🚫 Driver has been banned successfully!");
                } else {
                    System.out.println("❌ Invalid ID or driver status was not 'Approved'.");
                }
            }

        } catch (SQLException e) {
            System.out.println("Error banning driver: " + e.getMessage());
        }
    }

    public static void reapplyAsDriver(String email) {
        try (Connection conn = config.connectDB();
             PreparedStatement pstmt = conn.prepareStatement("UPDATE tble_user SET status = 'Pending' WHERE email = ? AND type = 'Driver' AND status = 'Banned'")) {

            pstmt.setString(1, email);
            int rows = pstmt.executeUpdate();

            if (rows > 0) {
                System.out.println("📝 Your reapplication has been submitted. Please wait for admin approval.");
            }
        } catch (SQLException e) {
            System.out.println("Error reapplying: " + e.getMessage());
        }
    }

    /**
     * Admin: view all feedback and optionally ban a driver based on feedback.
     */
    public static void viewAllFeedback() {
        System.out.println("\n--- ALL FEEDBACK ---");
        String sql = "SELECT f.feedback_id, f.ride_id, p.name AS passenger_name, d.name AS driver_name, f.rating, f.comments, f.feedback_time " +
                "FROM tble_feedback f " +
                "LEFT JOIN tble_user p ON f.passenger_id = p.user_id " +
                "LEFT JOIN tble_user d ON f.driver_id = d.user_id " +
                "ORDER BY f.feedback_time DESC";

        try (Connection conn = config.connectDB();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            System.out.printf("%-5s %-7s %-20s %-20s %-6s %-40s %-20s\n", "ID", "RideID", "Passenger", "Driver", "Rate", "Comment", "Time");
            System.out.println("-------------------------------------------------------------------------------------------------------------------------------");

            boolean found = false;
            while (rs.next()) {
                found = true;
                String comment = rs.getString("comments");
                if (comment == null) comment = "";
                String shortComment = comment.length() > 38 ? comment.substring(0, 35) + "..." : comment;
                System.out.printf("%-5d %-7d %-20s %-20s %-6d %-40s %-20s\n",
                        rs.getInt("feedback_id"),
                        rs.getInt("ride_id"),
                        rs.getString("passenger_name"),
                        rs.getString("driver_name"),
                        rs.getInt("rating"),
                        shortComment,
                        rs.getString("feedback_time"));
            }

            if (!found) {
                System.out.println("No feedback found.");
                return;
            }

            // Option to ban driver based on feedback
            System.out.print("\nWould you like to ban a driver based on feedback? (Y/N): ");
            String ans = sc.nextLine();
            if (ans.equalsIgnoreCase("Y")) {
                System.out.print("Enter Driver ID to ban: ");
                while (!sc.hasNextInt()) {
                    System.out.println("Invalid input. Enter a number.");
                    sc.next();
                }
                int did = sc.nextInt();
                sc.nextLine();
                try (PreparedStatement banStmt = conn.prepareStatement("UPDATE tble_user SET status = 'Banned' WHERE user_id = ? AND type = 'Driver'")) {
                    banStmt.setInt(1, did);
                    if (banStmt.executeUpdate() > 0) {
                        System.out.println("🚫 Driver " + did + " has been banned.");
                    } else {
                        System.out.println("❌ Could not ban driver. Check ID or driver might already be banned.");
                    }
                } catch (SQLException e) {
                    System.out.println("Error banning driver: " + e.getMessage());
                }
            }

        } catch (SQLException e) {
            System.out.println("Error fetching feedback: " + e.getMessage());
        }
    }

    public static void adminMenu() {
        int choice;
        do {
            System.out.println("\n===== ADMIN MENU =====");
            System.out.println("1. View All Users");
            System.out.println("2. Approve Pending Drivers");
            System.out.println("3. Ban / Remove Driver");
            System.out.println("4. View All Feedback");
            System.out.println("5. Logout");
            System.out.print("Enter Choice: ");

            while (!sc.hasNextInt()) {
                System.out.println("Invalid input.");
                sc.next();
            }
            choice = sc.nextInt();
            sc.nextLine();

            switch (choice) {
                case 1:
                    viewUsers();
                    break;
                case 2:
                    approveDrivers();
                    break;
                case 3:
                    banDriver();
                    break;
                case 4:
                    viewAllFeedback();
                    break;
                case 5:
                    System.out.println("Logging out...");
                    break;
                default:
                    System.out.println("Invalid choice!");
            }
        } while (choice != 5);
    }

    // =============================================================
    // PASSENGER METHODS
    // =============================================================

    /**
     * Shows drivers who are Approved AND not currently assigned to an 'Accepted' or 'Awaiting Payment' ride.
     * @return true if available drivers were found, false otherwise.
     */
    public static boolean viewAvailableDrivers() {
        System.out.println("\n--- AVAILABLE DRIVERS ---");
        // SQL: Exclude drivers who have an 'Accepted' or 'Awaiting Payment' ride.
        String sql = "SELECT user_id, name, vehicle_model, vehicle_plate FROM tble_user WHERE type = 'Driver' AND status = 'Approved' " +
                "AND user_id NOT IN (SELECT driver_id FROM tble_ride WHERE status IN ('Accepted', 'Awaiting Payment'))";

        boolean found = false;

        try (Connection conn = config.connectDB();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            System.out.printf("%-5s %-20s %-20s %-15s\n", "ID", "Driver Name", "Car Model", "Plate No.");
            System.out.println("----------------------------------------------------------------------------");

            while (rs.next()) {
                found = true;
                System.out.printf("%-5d %-20s %-20s %-15s\n",
                        rs.getInt("user_id"),
                        rs.getString("name"),
                        rs.getString("vehicle_model"),
                        rs.getString("vehicle_plate"));
            }
            if (!found) System.out.println("No drivers are currently available.");

        } catch (SQLException e) {
            System.out.println("Error fetching drivers: " + e.getMessage());
        }
        return found;
    }

    /**
     * Books a ride. Fare column is omitted as the driver sets it later.
     */
    public static void bookRide(int passengerId) {
        // Capture the result of the viewAvailableDrivers call
        boolean driversFound = viewAvailableDrivers();

        System.out.println("\n--- BOOK A RIDE ---");

        // LOGIC TO ASK TO CONTINUE IF NO DRIVERS ARE AVAILABLE
        if (!driversFound) {
            System.out.print("⚠️ No drivers are currently available. Do you want to continue attempting to book a driver? (Y/N): ");
            String continueChoice = sc.nextLine();
            if (!continueChoice.equalsIgnoreCase("Y")) {
                System.out.println("Booking cancelled.");
                return; // Exit the method
            }
        }

        System.out.print("Enter the ID of the driver you want to choose: ");
        int chosenDriverId;
        while (!sc.hasNextInt()) {
            System.out.println("Invalid input. Please enter a number.");
            sc.next();
        }
        chosenDriverId = sc.nextInt();
        sc.nextLine();

        // Use a single connection for the entire booking process
        try (Connection conn = config.connectDB()) {

            // 1. PASSENGER RIDE CHECK: Ensure the passenger doesn't already have an active ride.
            // Check for 'Accepted' or 'Awaiting Payment' status
            String passengerCheckSql = "SELECT COUNT(*) FROM tble_ride WHERE passenger_id = ? AND status IN ('Accepted', 'Awaiting Payment')";
            try (PreparedStatement passengerCheckPstmt = conn.prepareStatement(passengerCheckSql)) {
                passengerCheckPstmt.setInt(1, passengerId);
                ResultSet rs = passengerCheckPstmt.executeQuery();
                if (rs.next() && rs.getInt(1) > 0) {
                    System.out.println("❌ Failed to book ride. You already have an **active ride** booked. Please complete or pay for it first.");
                    return; // Exit the method if passenger is already busy
                }
            }

            // 2. DRIVER AVAILABILITY CHECK: Ensure the chosen driver is not already busy.
            String driverCheckSql = "SELECT COUNT(*) FROM tble_ride WHERE driver_id = ? AND status IN ('Accepted', 'Awaiting Payment')";
            try (PreparedStatement driverCheckPstmt = conn.prepareStatement(driverCheckSql)) {
                driverCheckPstmt.setInt(1, chosenDriverId);
                ResultSet rs = driverCheckPstmt.executeQuery();
                if (rs.next() && rs.getInt(1) > 0) {
                    System.out.println("❌ Failed to book ride. Driver " + chosenDriverId + " is already busy with another ride.");
                    return; // Exit the method if driver is busy
                }
            }

            // 3. INPUT & BOOKING
            System.out.print("Enter Pickup Location: ");
            String pickup = sc.nextLine();

            System.out.print("Enter Dropoff Location: ");
            String dropoff = sc.nextLine();

            // SQL: Fare column is omitted here (set to NULL), driver sets it later
            String sql = "INSERT INTO tble_ride (passenger_id, driver_id, pickup_loc, dropoff_loc, status, ride_time) VALUES (?, ?, ?, ?, 'Accepted', CURRENT_TIMESTAMP)";

            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {

                pstmt.setInt(1, passengerId);
                pstmt.setInt(2, chosenDriverId);
                pstmt.setString(3, pickup);
                pstmt.setString(4, dropoff);

                int rows = pstmt.executeUpdate();
                if (rows > 0) {
                    System.out.println("✅ Ride booked successfully! Driver " + chosenDriverId + " has been assigned.");
                } else {
                    System.out.println("❌ Failed to book ride. Check driver ID.");
                }
            }
        } catch (SQLException e) {
            System.out.println("Error booking ride: " + e.getMessage());
        }
    }

    public static void checkRideStatus(int passengerId) {
        System.out.println("\n--- MY RIDE STATUS ---");
        String sql = "SELECT r.ride_id, r.pickup_loc, r.dropoff_loc, r.status, r.fare, u.name AS driver_name " +
                "FROM tble_ride r " +
                "LEFT JOIN tble_user u ON r.driver_id = u.user_id " +
                "WHERE r.passenger_id = ? AND r.status IN ('Accepted', 'Awaiting Payment', 'Completed')";

        try (Connection conn = config.connectDB();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, passengerId);
            ResultSet rs = pstmt.executeQuery();

            System.out.printf("%-5s %-15s %-15s %-12s %-10s %-20s\n", "ID", "Pickup", "Dropoff", "Status", "Fare", "Driver");
            System.out.println("-----------------------------------------------------------------------------------------");

            boolean found = false;
            while (rs.next()) {
                found = true;
                String status = rs.getString("status");
                String driverName = rs.getString("driver_name");
                double fare = rs.getDouble("fare");
                String fareDisplay = (fare > 0.0) ? String.format("$%.2f", fare) : "N/A";

                if (status.equalsIgnoreCase("Accepted")) {
                    driverName = (driverName != null ? driverName : "N/A") + " (En Route)";
                } else if (status.equalsIgnoreCase("Awaiting Payment")) {
                    driverName = (driverName != null ? driverName : "N/A") + " (Fare Set)";
                } else if (status.equalsIgnoreCase("Completed")) {
                    driverName = (driverName != null ? driverName : "N/A") + " (Paid)";
                } else {
                    driverName = "N/A";
                }

                System.out.printf("%-5d %-15s %-15s %-12s %-10s %-20s\n",
                        rs.getInt("ride_id"),
                        rs.getString("pickup_loc"),
                        rs.getString("dropoff_loc"),
                        status,
                        fareDisplay,
                        driverName);
            }
            if (!found) System.out.println("You have no active or recently completed ride bookings.");

        } catch (SQLException e) {
            System.out.println("Error checking status: " + e.getMessage());
        }
    }

    /**
     * Finds the ride ready for payment, gets payment method, and sets status to 'Completed'.
     */
    public static void payForRide(int passengerId) {
        System.out.println("\n--- PAY FOR RIDE ---");

        // Find the currently active ride for this passenger that is awaiting payment
        String findRideSql = "SELECT ride_id, dropoff_loc, fare FROM tble_ride WHERE passenger_id = ? AND status = 'Awaiting Payment'";
        int activeRideId = -1;
        String dropoffLocation = "";
        double rideFare = 0.0;

        try (Connection conn = config.connectDB();
             PreparedStatement findPstmt = conn.prepareStatement(findRideSql)) {

            findPstmt.setInt(1, passengerId);
            ResultSet rs = findPstmt.executeQuery();

            if (rs.next()) {
                activeRideId = rs.getInt("ride_id");
                dropoffLocation = rs.getString("dropoff_loc");
                rideFare = rs.getDouble("fare");
            } else {
                System.out.println("⚠️ No active ride found that is ready for payment (Status: Awaiting Payment).");
                return;
            }

            // If a ride is found, prompt for payment details
            System.out.println("Ride ID " + activeRideId + " to " + dropoffLocation + " has a total fare of $" + String.format("%.2f", rideFare) + ".");
            System.out.print("Enter Payment Method (e.g., Cash, Card, Mobile Pay): ");
            String paymentMethod = sc.nextLine();

            // Update the ride status to Completed and record the payment method
            String updateSql = "UPDATE tble_ride SET status = 'Completed', payment_method = ? WHERE ride_id = ?";
            try (PreparedStatement updatePstmt = conn.prepareStatement(updateSql)) {
                updatePstmt.setString(1, paymentMethod);
                updatePstmt.setInt(2, activeRideId);

                if (updatePstmt.executeUpdate() > 0) {
                    System.out.println("✅ Payment successful via " + paymentMethod + "! Ride " + activeRideId + " is now completed.");
                } else {
                    System.out.println("❌ Error updating ride status.");
                }
            }

        } catch (SQLException e) {
            System.out.println("Error processing payment: " + e.getMessage());
        }
    }

    /**
     * Passenger can leave feedback on completed rides (option available anytime in passenger menu).
     * We list Completed rides that do not yet have feedback and allow the passenger to leave a rating+comment.
     */
    public static void leaveFeedback(int passengerId) {
        System.out.println("\n--- LEAVE FEEDBACK ---");

        String sqlList = "SELECT r.ride_id, r.driver_id, r.pickup_loc, r.dropoff_loc, u.name AS driver_name " +
                "FROM tble_ride r " +
                "LEFT JOIN tble_user u ON r.driver_id = u.user_id " +
                "WHERE r.passenger_id = ? AND r.status = 'Completed' " +
                "AND r.ride_id NOT IN (SELECT ride_id FROM tble_feedback WHERE passenger_id = ?)";

        try (Connection conn = config.connectDB();
             PreparedStatement pstmt = conn.prepareStatement(sqlList)) {

            pstmt.setInt(1, passengerId);
            pstmt.setInt(2, passengerId);
            ResultSet rs = pstmt.executeQuery();

            System.out.printf("%-5s %-7s %-20s %-20s\n", "No.", "RideID", "Driver", "Dropoff");
            System.out.println("-----------------------------------------------------------");

            List<Integer> rideIds = new ArrayList<>();
            while (rs.next()) {
                int rideId = rs.getInt("ride_id");
                rideIds.add(rideId);
                System.out.printf("%-5d %-7d %-20s %-20s\n", rideIds.size(), rideId,
                        rs.getString("driver_name"),
                        rs.getString("dropoff_loc"));
            }

            if (rideIds.isEmpty()) {
                System.out.println("You have no completed rides that need feedback.");
                return;
            }

            System.out.print("\nEnter the Ride ID you want to leave feedback for: ");
            while (!sc.hasNextInt()) {
                System.out.println("Invalid input. Please enter a number.");
                sc.next();
            }
            int chosenRideId = sc.nextInt();
            sc.nextLine();

            if (!rideIds.contains(chosenRideId)) {
                System.out.println("❌ Ride ID not in the list or feedback already given.");
                return;
            }

            // Get driver_id for the chosen ride
            int driverId = -1;
            try (PreparedStatement getDriver = conn.prepareStatement("SELECT driver_id FROM tble_ride WHERE ride_id = ?")) {
                getDriver.setInt(1, chosenRideId);
                ResultSet r2 = getDriver.executeQuery();
                if (r2.next()) {
                    driverId = r2.getInt("driver_id");
                } else {
                    System.out.println("Error: Ride not found.");
                    return;
                }
            }

            // Get rating
            int rating = 0;
            do {
                System.out.print("Enter rating (1-5): ");
                while (!sc.hasNextInt()) {
                    System.out.println("Invalid input. Enter a number between 1 and 5.");
                    sc.next();
                }
                rating = sc.nextInt();
                sc.nextLine();
            } while (rating < 1 || rating > 5);

            System.out.print("Enter comments (optional): ");
            String comments = sc.nextLine();

            // Insert feedback (only once per ride per passenger)
            String checkSql = "SELECT COUNT(*) FROM tble_feedback WHERE ride_id = ? AND passenger_id = ?";
            try (PreparedStatement checkStmt = conn.prepareStatement(checkSql)) {
                checkStmt.setInt(1, chosenRideId);
                checkStmt.setInt(2, passengerId);
                ResultSet c = checkStmt.executeQuery();
                if (c.next() && c.getInt(1) > 0) {
                    System.out.println("❌ Feedback for this ride already exists.");
                    return;
                }
            }

            String insertSql = "INSERT INTO tble_feedback (ride_id, passenger_id, driver_id, rating, comments, feedback_time) VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP)";
            try (PreparedStatement insertPstmt = conn.prepareStatement(insertSql)) {
                insertPstmt.setInt(1, chosenRideId);
                insertPstmt.setInt(2, passengerId);
                insertPstmt.setInt(3, driverId);
                insertPstmt.setInt(4, rating);
                insertPstmt.setString(5, comments);

                if (insertPstmt.executeUpdate() > 0) {
                    System.out.println("✅ Thank you! Your feedback has been recorded.");
                } else {
                    System.out.println("❌ Failed to save feedback.");
                }
            }

        } catch (SQLException e) {
            System.out.println("Error leaving feedback: " + e.getMessage());
        }
    }

    public static void passengerMenu(int userId) {
        int choice;
        do {
            System.out.println("\n===== PASSENGER MENU =====");
            System.out.println("1. View Available Drivers");
            System.out.println("2. Book a Ride");
            System.out.println("3. Check Ride Status");
            System.out.println("4. Pay for Ride");
            System.out.println("5. Leave Feedback");
            System.out.println("6. Logout");
            System.out.print("Enter Choice: ");

            while (!sc.hasNextInt()) {
                System.out.println("Invalid input. Please enter a number.");
                sc.next();
            }
            choice = sc.nextInt();
            sc.nextLine();

            switch (choice) {
                case 1:
                    viewAvailableDrivers();
                    break;
                case 2:
                    bookRide(userId);
                    break;
                case 3:
                    checkRideStatus(userId);
                    break;
                case 4:
                    payForRide(userId);
                    break;
                case 5:
                    leaveFeedback(userId);
                    break;
                case 6:
                    System.out.println("Logging out...");
                    break;
                default:
                    System.out.println("Invalid choice!");
            }
        } while (choice != 6);
    }

    // =============================================================
    // DRIVER METHODS
    // =============================================================

    public static void viewMyAssignedRides(int driverId) {
        System.out.println("\n--- YOUR ASSIGNED RIDES (Status: Accepted) ---");
        // Drivers only see rides they need to complete (Status = 'Accepted')
        String sql = "SELECT r.ride_id, u.name AS passenger_name, r.pickup_loc, r.dropoff_loc " +
                "FROM tble_ride r " +
                "JOIN tble_user u ON r.passenger_id = u.user_id " +
                "WHERE r.driver_id = ? AND r.status = 'Accepted'";

        try (Connection conn = config.connectDB();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, driverId);
            ResultSet rs = pstmt.executeQuery();

            boolean found = false;
            System.out.printf("%-5s %-20s %-20s %-20s\n", "ID", "Passenger", "Pickup", "Dropoff");
            System.out.println("--------------------------------------------------------------------------------");

            while (rs.next()) {
                found = true;
                System.out.printf("%-5d %-20s %-20s %-20s\n",
                        rs.getInt("ride_id"),
                        rs.getString("passenger_name"),
                        rs.getString("pickup_loc"),
                        rs.getString("dropoff_loc"));
            }

            if (!found) System.out.println("No rides currently assigned to you.");

        } catch (SQLException e) {
            System.out.println("Error loading assigned rides: " + e.getMessage());
        }
    }

    /**
     * Driver sets the fare and marks the ride as 'Awaiting Payment'.
     */
    public static void setFareAndCompleteRide(int driverId) {
        System.out.println("\n--- SET FARE AND AWAIT PAYMENT ---");

        // 1. Fetch current 'Accepted' rides
        String sql = "SELECT r.ride_id, u.name AS passenger_name, r.pickup_loc, r.dropoff_loc " +
                "FROM tble_ride r " +
                "JOIN tble_user u ON r.passenger_id = u.user_id " +
                "WHERE r.driver_id = ? AND r.status = 'Accepted'";

        List<Integer> validRideIds = new ArrayList<>();

        try (Connection conn = config.connectDB();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, driverId);
            ResultSet rs = pstmt.executeQuery();

            boolean found = false;
            System.out.printf("%-5s %-20s %-20s %-20s\n", "ID", "Passenger", "Pickup", "Dropoff");
            System.out.println("--------------------------------------------------------------------------------");

            while (rs.next()) {
                found = true;
                int rideId = rs.getInt("ride_id");
                validRideIds.add(rideId);
                System.out.printf("%-5d %-20s %-20s %-20s\n",
                        rideId,
                        rs.getString("passenger_name"),
                        rs.getString("pickup_loc"),
                        rs.getString("dropoff_loc"));
            }

            if (!found) {
                System.out.println("No active rides (Status: Accepted) to complete.");
                return;
            }

        } catch (SQLException e) {
            System.out.println("Error loading assigned rides: " + e.getMessage());
            return;
        }

        // 2. INPUT AND VALIDATION
        System.out.print("\nEnter Ride ID to set fare for: ");
        int rid;
        while (!sc.hasNextInt()) {
            System.out.println("Invalid input. Please enter a number.");
            sc.next();
        }
        rid = sc.nextInt();
        sc.nextLine();

        if (!validRideIds.contains(rid)) {
            System.out.println("❌ Error: Ride ID " + rid + " is not an active ride assigned to you.");
            return;
        }

        System.out.print("Enter Total Ride Fare (e.g., 25.50): $");
        double fare;
        while (!sc.hasNextDouble()) {
            System.out.println("Invalid input. Please enter a dollar amount (e.g., 15.00).");
            sc.next();
        }
        fare = sc.nextDouble();
        sc.nextLine();

        // 3. UPDATE DATABASE: Set Fare and change status to 'Awaiting Payment'
        try (Connection conn = config.connectDB();
             PreparedStatement pstmt = conn.prepareStatement("UPDATE tble_ride SET status = 'Awaiting Payment', fare = ? WHERE ride_id = ? AND driver_id = ?")) {

            pstmt.setDouble(1, fare);
            pstmt.setInt(2, rid);
            pstmt.setInt(3, driverId);

            if (pstmt.executeUpdate() > 0) {
                System.out.println("✅ Fare set to $" + String.format("%.2f", fare) + ". Ride " + rid + " is now **Awaiting Payment** from the passenger.");
            } else {
                System.out.println("❌ Update failed.");
            }
        } catch (SQLException e) {
            System.out.println("Database Error: " + e.getMessage());
        }
    }


    public static void driverMenu(int driverId) {
        int choice;
        do {
            System.out.println("\n===== DRIVER MENU =====");
            System.out.println("1. View My Assigned Rides");
            System.out.println("2. Set Fare / Complete Ride");
            System.out.println("3. Logout");
            System.out.print("Enter Choice: ");

            while (!sc.hasNextInt()) {
                System.out.println("Invalid input.");
                sc.next();
            }
            choice = sc.nextInt();
            sc.nextLine();

            switch (choice) {
                case 1:
                    viewMyAssignedRides(driverId);
                    break;
                case 2:
                    setFareAndCompleteRide(driverId);
                    break;
                case 3:
                    System.out.println("Logging out...");
                    break;
                default:
                    System.out.println("Invalid choice.");
            }
        } while (choice != 3);
    }

    // =============================================================
    // MAIN METHOD
    // =============================================================

    public static void main(String[] args) {
        config db = new config();

        createDefaultAdmin();

        int choice;
        char cont;

        do {
            System.out.println("\n===== MAIN MENU =====");
            System.out.println("1. Login");
            System.out.println("2. Register");
            System.out.println("3. Exit");
            System.out.print("Enter Choice: ");

            while (!sc.hasNextInt()) {
                System.out.println("Enter a number only.");
                sc.next();
            }
            choice = sc.nextInt();
            sc.nextLine(); // Consume newline after reading int

            switch (choice) {
                case 1:
                    System.out.print("Enter Email: ");
                    String em = sc.nextLine();
                    System.out.print("Enter Password: ");
                    String pas = sc.nextLine();

                    String hashedPas;
                    try {
                        hashedPas = config.hashPassword(pas);
                    } catch (RuntimeException e) {
                        System.out.println("❌ Login Error: " + e.getMessage());
                        break;
                    }

                    try (Connection conn = config.connectDB();
                         PreparedStatement pstmt = conn.prepareStatement("SELECT * FROM tble_user WHERE email = ? AND pass = ?")) {
                        pstmt.setString(1, em);
                        pstmt.setString(2, hashedPas);
                        ResultSet rs = pstmt.executeQuery();

                        if (!rs.next()) {
                            System.out.println("❌ INVALID CREDENTIALS");
                        } else {
                            String type = rs.getString("type");
                            String status = rs.getString("status");
                            int userId = rs.getInt("user_id");

                            System.out.println("\nLOGIN SUCCESS!");

                            if (type.equalsIgnoreCase("Passenger")) {
                                System.out.println("WELCOME PASSENGER " + rs.getString("name"));
                                passengerMenu(userId);

                            } else if (type.equalsIgnoreCase("Driver")) {
                                if (status.equalsIgnoreCase("Pending")) {
                                    System.out.println("⚠️ Your account is still pending approval.");
                                } else if (status.equalsIgnoreCase("Banned")) {
                                    System.out.print("🚫 You are banned. Reapply? (Y/N): ");
                                    char ans = sc.next().charAt(0);
                                    if (ans == 'Y' || ans == 'y') {
                                        reapplyAsDriver(em);
                                    }
                                } else {
                                    System.out.println("WELCOME DRIVER " + rs.getString("name"));
                                    driverMenu(userId);
                                }
                            } else if (type.equalsIgnoreCase("Admin")) {
                                System.out.println("WELCOME ADMIN!");
                                adminMenu();
                            }
                        }
                    } catch (Exception e) {
                        System.out.println("Error: " + e.getMessage());
                    }
                    break;

                case 2:
                    System.out.print("Enter Name: ");
                    String name = sc.nextLine();
                    System.out.print("Enter Email: ");
                    String email = sc.nextLine();

                    boolean emailExists = false;
                    try (Connection conn = config.connectDB();
                         PreparedStatement pstmt = conn.prepareStatement("SELECT * FROM tble_user WHERE email=?")) {
                        pstmt.setString(1, email);
                        ResultSet rs = pstmt.executeQuery();
                        if (rs.next()) {
                            System.out.println("❌ Email already exists!");
                            emailExists = true;
                        }
                    } catch (Exception e) {
                        System.out.println("Error: " + e.getMessage());
                    }

                    if (emailExists) break;

                    System.out.print("Enter Type (1=Passenger, 2=Driver): ");
                    int typeChoice;
                    while (!sc.hasNextInt()) {
                        System.out.println("Invalid input. Enter 1 or 2.");
                        sc.next();
                    }
                    typeChoice = sc.nextInt();
                    sc.nextLine(); // Consume newline after reading int
                    String tp = typeChoice == 1 ? "Passenger" : "Driver";
                    String status = tp.equals("Passenger") ? "Approved" : "Pending";

                    System.out.print("Enter Password: ");
                    String pass = sc.nextLine();

                    String hashedPassword;
                    try {
                        hashedPassword = config.hashPassword(pass);
                    } catch (RuntimeException e) {
                        System.out.println("❌ Registration Error: " + e.getMessage());
                        break;
                    }

                    // For Driver registration, collect vehicle details
                    if (tp.equals("Driver")) {
                        System.out.print("Enter Vehicle Model: ");
                        String vehicleModel = sc.nextLine();
                        System.out.print("Enter Vehicle Plate: ");
                        String vehiclePlate = sc.nextLine();

                        String driverSql = "INSERT INTO tble_user(name, email, type, status, pass, vehicle_model, vehicle_plate) VALUES (?, ?, ?, ?, ?, ?, ?)";
                        db.addRecord(driverSql, name, email, tp, status, hashedPassword, vehicleModel, vehiclePlate);
                    } else {
                        String passengerSql = "INSERT INTO tble_user(name, email, type, status, pass) VALUES (?, ?, ?, ?, ?)";
                        db.addRecord(passengerSql, name, email, tp, status, hashedPassword);
                    }

                    System.out.println("✅ Registration successful! You can now log in.");
                    break;

                case 3:
                    System.out.println("Thank you! Program ended.");
                    sc.close();
                    System.exit(0);
                    break;

                default:
                    System.out.println("Invalid Choice");
            }

            System.out.print("\nReturn to Main Menu? (Y/N): ");
            cont = sc.next().charAt(0);
            sc.nextLine(); 

        } while (cont == 'Y' || cont == 'y');

        sc.close();
    }
}
