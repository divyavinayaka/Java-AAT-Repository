package penny;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/** All MySQL access for Penny (JDBC + plain SQL). The UI in Main never writes SQL itself. */
public class Database {
    public record UserRow(int id, String username, String displayName, double income, double budget,
                          double dailyLimit, String tip, boolean configured) {}
    public record TxnRow(int id, String description, String category, double amount, String type, LocalDate date) {}
    public record GoalRow(int id, String name, double target, double saved) {}

    private static final List<String> DEFAULT_CATEGORIES =
            List.of("Food", "Transport", "Education", "Shopping", "Bills", "Entertainment", "Other");

    private Database() {}

    // ---------------- Passwords (salted SHA-256, never stored in plain text) ----------------
    private static String hash(String password, String salt) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(salt.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(md.digest(password.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String newPasswordHash(String password) {
        byte[] s = new byte[16];
        new SecureRandom().nextBytes(s);
        String salt = HexFormat.of().formatHex(s);
        return salt + ":" + hash(password, salt);
    }

    private static boolean passwordMatches(String password, String stored) {
        int i = stored.indexOf(':');
        if (i < 0) return false;
        return hash(password, stored.substring(0, i)).equals(stored.substring(i + 1));
    }

    // ---------------- Users ----------------
    public static boolean usernameExists(String username) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT 1 FROM users WHERE username = ?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    /** Creates the account and its default categories; returns the new user. */
    public static UserRow createUser(String username, String password, String displayName) throws SQLException {
        try (Connection c = DBConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                int id;
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO users (username, password_hash, display_name) VALUES (?,?,?)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, username);
                    ps.setString(2, newPasswordHash(password));
                    ps.setString(3, displayName);
                    ps.executeUpdate();
                    try (ResultSet k = ps.getGeneratedKeys()) { k.next(); id = k.getInt(1); }
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO categories (user_id, name) VALUES (?,?)")) {
                    for (String name : DEFAULT_CATEGORIES) {
                        ps.setInt(1, id); ps.setString(2, name); ps.addBatch();
                    }
                    ps.executeBatch();
                }
                c.commit();
                return findById(c, id);
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        }
    }

    /** Returns the user if username/password match, otherwise null. */
    public static UserRow login(String username, String password) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM users WHERE username = ?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                if (!passwordMatches(password, rs.getString("password_hash"))) return null;
                return toUser(rs);
            }
        }
    }

    private static UserRow findById(Connection c, int id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT * FROM users WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return toUser(rs); }
        }
    }

    private static UserRow toUser(ResultSet rs) throws SQLException {
        double daily = rs.getDouble("daily_limit");
        if (rs.wasNull()) daily = -1;
        return new UserRow(rs.getInt("id"), rs.getString("username"), rs.getString("display_name"),
                rs.getDouble("monthly_income"), rs.getDouble("monthly_budget"), daily,
                rs.getString("money_tip"), rs.getBoolean("profile_configured"));
    }

    /** Saves profile + money settings. newPassword may be null to keep the current one. dailyLimit -1 = auto. */
    public static void saveProfile(int userId, String username, String newPassword, String displayName,
                                   double income, double budget, double dailyLimit, String tip,
                                   boolean configured) throws SQLException {
        String sql = "UPDATE users SET username=?, display_name=?, monthly_income=?, monthly_budget=?, "
                + "daily_limit=?, money_tip=?, profile_configured=?"
                + (newPassword != null ? ", password_hash=?" : "") + " WHERE id=?";
        try (Connection c = DBConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            int i = 1;
            ps.setString(i++, username);
            ps.setString(i++, displayName);
            ps.setDouble(i++, income);
            ps.setDouble(i++, budget);
            if (dailyLimit < 0) ps.setNull(i++, Types.DECIMAL); else ps.setDouble(i++, dailyLimit);
            ps.setString(i++, tip);
            ps.setBoolean(i++, configured);
            if (newPassword != null) ps.setString(i++, newPasswordHash(newPassword));
            ps.setInt(i, userId);
            ps.executeUpdate();
        }
    }

    // ---------------- Transactions ----------------
    public static List<TxnRow> loadTransactions(int userId) throws SQLException {
        List<TxnRow> list = new ArrayList<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT * FROM transactions WHERE user_id = ? ORDER BY txn_date DESC, id DESC")) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new TxnRow(rs.getInt("id"), rs.getString("description"), rs.getString("category"),
                            rs.getDouble("amount"), rs.getString("type"), rs.getDate("txn_date").toLocalDate()));
                }
            }
        }
        return list;
    }

    /** Inserts a transaction (and, for income, updates the user's monthly income in the same DB transaction). */
    public static int addTransaction(int userId, String description, String category, double amount,
                                     String type, LocalDate date, double newMonthlyIncome) throws SQLException {
        try (Connection c = DBConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                int id;
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO transactions (user_id, description, category, amount, type, txn_date) "
                                + "VALUES (?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, userId); ps.setString(2, description); ps.setString(3, category);
                    ps.setDouble(4, amount); ps.setString(5, type); ps.setDate(6, Date.valueOf(date));
                    ps.executeUpdate();
                    try (ResultSet k = ps.getGeneratedKeys()) { k.next(); id = k.getInt(1); }
                }
                if (type.equals("Income")) {
                    try (PreparedStatement ps = c.prepareStatement(
                            "UPDATE users SET monthly_income = ? WHERE id = ?")) {
                        ps.setDouble(1, newMonthlyIncome); ps.setInt(2, userId); ps.executeUpdate();
                    }
                }
                c.commit();
                return id;
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        }
    }

    public static void deleteAllTransactions(int userId) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM transactions WHERE user_id = ?")) {
            ps.setInt(1, userId);
            ps.executeUpdate();
        }
    }

    // ---------------- Categories ----------------
    public static List<String> loadCategories(int userId) throws SQLException {
        List<String> list = new ArrayList<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT name FROM categories WHERE user_id = ? ORDER BY id")) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) list.add(rs.getString(1)); }
        }
        return list;
    }

    public static void addCategory(int userId, String name) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("INSERT INTO categories (user_id, name) VALUES (?,?)")) {
            ps.setInt(1, userId); ps.setString(2, name); ps.executeUpdate();
        }
    }

    /** Renames the category and every transaction that uses it. */
    public static void renameCategory(int userId, String oldName, String newName) throws SQLException {
        try (Connection c = DBConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE categories SET name=? WHERE user_id=? AND name=?")) {
                    ps.setString(1, newName); ps.setInt(2, userId); ps.setString(3, oldName); ps.executeUpdate();
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE transactions SET category=? WHERE user_id=? AND category=?")) {
                    ps.setString(1, newName); ps.setInt(2, userId); ps.setString(3, oldName); ps.executeUpdate();
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        }
    }

    public static void deleteCategory(int userId, String name) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM categories WHERE user_id=? AND name=?")) {
            ps.setInt(1, userId); ps.setString(2, name); ps.executeUpdate();
        }
    }

    // ---------------- Savings goals ----------------
    public static List<GoalRow> loadGoals(int userId) throws SQLException {
        List<GoalRow> list = new ArrayList<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT * FROM goals WHERE user_id = ? ORDER BY id")) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new GoalRow(rs.getInt("id"), rs.getString("name"),
                            rs.getDouble("target"), rs.getDouble("saved")));
                }
            }
        }
        return list;
    }

    public static int addGoal(int userId, String name, double target) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO goals (user_id, name, target) VALUES (?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, userId); ps.setString(2, name); ps.setDouble(3, target);
            ps.executeUpdate();
            try (ResultSet k = ps.getGeneratedKeys()) { k.next(); return k.getInt(1); }
        }
    }
}
