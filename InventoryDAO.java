import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** Database access for the `inventory` table. Ingredient names are unique. */
public class InventoryDAO {

    public static List<CoffeeKuteeraApp.InventoryItem> getAll() throws SQLException {
        List<CoffeeKuteeraApp.InventoryItem> list = new ArrayList<>();
        try (Connection c = DBConnection.get();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM inventory ORDER BY inventory_id")) {
            while (rs.next()) {
                list.add(new CoffeeKuteeraApp.InventoryItem(
                        rs.getString("name"),
                        rs.getString("unit"),
                        rs.getDouble("quantity"),
                        rs.getDouble("min_threshold")));
            }
        }
        return list;
    }

    public static void insert(CoffeeKuteeraApp.InventoryItem i) throws SQLException {
        String sql = "INSERT INTO inventory (name, unit, quantity, min_threshold) VALUES (?,?,?,?)";
        try (Connection c = DBConnection.get();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, i.name);
            ps.setString(2, i.unit);
            ps.setDouble(3, i.qty);
            ps.setDouble(4, i.minThreshold);
            ps.executeUpdate();
        }
    }

    public static void updateQuantity(String name, double qty) throws SQLException {
        try (Connection c = DBConnection.get();
             PreparedStatement ps = c.prepareStatement("UPDATE inventory SET quantity = ? WHERE name = ?")) {
            ps.setDouble(1, qty);
            ps.setString(2, name);
            ps.executeUpdate();
        }
    }
}
