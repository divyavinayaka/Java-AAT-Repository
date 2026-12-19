package penny;

import java.sql.*;

public class DBConnection {
    private static final String URL =
        "jdbc:mysql://localhost:3306/expense_tracker?serverTimezone=Asia/Kolkata";
    private static final String USER = "tracker";
    private static final String PASS = "Tracker@123";

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASS);
    }

    public static void main(String[] args) {
        try (Connection ignored = getConnection()) {
            System.out.println("Connected to MySQL!");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
