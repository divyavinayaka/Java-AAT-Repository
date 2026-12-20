import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** Database access for the `menu_items` table. */
public class MenuItemDAO {

    public static List<CoffeeKuteeraApp.MenuItem> getAll() throws SQLException {
        List<CoffeeKuteeraApp.MenuItem> list = new ArrayList<>();
        // LENGTH first so M100 sorts after M99
        String sql = "SELECT * FROM menu_items ORDER BY LENGTH(item_id), item_id";
        try (Connection c = DBConnection.get();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new CoffeeKuteeraApp.MenuItem(
                        rs.getString("item_id"),
                        rs.getString("name"),
                        rs.getString("category"),
                        rs.getDouble("price"),
                        rs.getBoolean("available")));
            }
        }
        return list;
    }

    /** Next free id number, e.g. 13 if the highest existing id is M12. */
    public static int nextIdNumber() throws SQLException {
        String sql = "SELECT COALESCE(MAX(CAST(SUBSTRING(item_id, 2) AS UNSIGNED)), 0) + 1 FROM menu_items";
        try (Connection c = DBConnection.get();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 1;
        }
    }

    public static void insert(CoffeeKuteeraApp.MenuItem m) throws SQLException {
        String sql = "INSERT INTO menu_items (item_id, name, category, price, available) VALUES (?,?,?,?,?)";
        try (Connection c = DBConnection.get();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, m.id);
            ps.setString(2, m.name);
            ps.setString(3, m.category);
            ps.setDouble(4, m.price);
            ps.setBoolean(5, m.available);
            ps.executeUpdate();
        }
    }

    public static void update(CoffeeKuteeraApp.MenuItem m) throws SQLException {
        String sql = "UPDATE menu_items SET name = ?, price = ?, available = ? WHERE item_id = ?";
        try (Connection c = DBConnection.get();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, m.name);
            ps.setDouble(2, m.price);
            ps.setBoolean(3, m.available);
            ps.setString(4, m.id);
            ps.executeUpdate();
        }
    }

    public static void delete(String itemId) throws SQLException {
        try (Connection c = DBConnection.get();
             PreparedStatement ps = c.prepareStatement("DELETE FROM menu_items WHERE item_id = ?")) {
            ps.setString(1, itemId);
            ps.executeUpdate();
        }
    }
}
