import java.sql.*;

/** Database access for the single-row `shop_settings` table. */
public class SettingsDAO {

    /** Returns {name, address, phone, gst}, or null if the row is missing. */
    public static String[] load() throws SQLException {
        try (Connection c = DBConnection.get();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT name, address, phone, gst FROM shop_settings WHERE id = 1")) {
            if (!rs.next()) return null;
            return new String[]{rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4)};
        }
    }

    public static void save(String name, String address, String phone, String gst) throws SQLException {
        // INSERT ... ON DUPLICATE KEY UPDATE also recreates the row if it was ever deleted
        String sql = "INSERT INTO shop_settings (id, name, address, phone, gst) VALUES (1,?,?,?,?) "
                   + "ON DUPLICATE KEY UPDATE name = VALUES(name), address = VALUES(address), "
                   + "phone = VALUES(phone), gst = VALUES(gst)";
        try (Connection c = DBConnection.get();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, address);
            ps.setString(3, phone);
            ps.setString(4, gst);
            ps.executeUpdate();
        }
    }
}
