import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** Database access for the `categories` table. */
public class CategoryDAO {

    public static List<String> getAll() throws SQLException {
        List<String> list = new ArrayList<>();
        try (Connection c = DBConnection.get();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT name FROM categories ORDER BY category_id")) {
            while (rs.next()) list.add(rs.getString("name"));
        }
        return list;
    }

    public static void insert(String name) throws SQLException {
        try (Connection c = DBConnection.get();
             PreparedStatement ps = c.prepareStatement("INSERT INTO categories (name) VALUES (?)")) {
            ps.setString(1, name);
            ps.executeUpdate();
        }
    }
}
