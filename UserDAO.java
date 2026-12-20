import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** Database access for the `users` table. */
public class UserDAO {

    private static CoffeeKuteeraApp.User fromRow(ResultSet rs) throws SQLException {
        return new CoffeeKuteeraApp.User(
                rs.getString("username"),
                rs.getString("password"),
                rs.getString("full_name"),
                CoffeeKuteeraApp.Role.valueOf(rs.getString("role")),
                rs.getString("phone"),
                rs.getString("shift"));
    }

    public static List<CoffeeKuteeraApp.User> getAll() throws SQLException {
        List<CoffeeKuteeraApp.User> list = new ArrayList<>();
        String sql = "SELECT * FROM users ORDER BY created_at, username";
        try (Connection c = DBConnection.get();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) list.add(fromRow(rs));
        }
        return list;
    }

    /** Returns the matching user, or null if username/password is wrong. */
    public static CoffeeKuteeraApp.User login(String username, String password) throws SQLException {
        String sql = "SELECT * FROM users WHERE username = ? AND password = ?";
        try (Connection c = DBConnection.get();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, password);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? fromRow(rs) : null;
            }
        }
    }

    public static boolean exists(String username) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE username = ?";
        try (Connection c = DBConnection.get();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public static void insert(CoffeeKuteeraApp.User u) throws SQLException {
        String sql = "INSERT INTO users (username, password, full_name, role, phone, shift) VALUES (?,?,?,?,?,?)";
        try (Connection c = DBConnection.get();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, u.username);
            ps.setString(2, u.password);
            ps.setString(3, u.fullName);
            ps.setString(4, u.role.name());
            ps.setString(5, u.phone);
            ps.setString(6, u.shift);
            ps.executeUpdate();
        }
    }
}
