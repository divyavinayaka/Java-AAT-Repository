import java.sql.*;
import java.util.*;

/** Database access for the `bills` and `bill_items` tables. */
public class BillDAO {

    /** Loads every bill (oldest first) together with its items. */
    public static List<CoffeeKuteeraApp.Bill> getAll() throws SQLException {
        List<CoffeeKuteeraApp.Bill> bills = new ArrayList<>();
        try (Connection c = DBConnection.get()) {

            // 1. all line items, grouped by bill number
            Map<String, List<CoffeeKuteeraApp.OrderLine>> linesByBill = new HashMap<>();
            String lineSql = "SELECT bill_no, item_id, item_name, unit_price, quantity FROM bill_items ORDER BY line_id";
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(lineSql)) {
                while (rs.next()) {
                    String itemId = rs.getString("item_id");           // may be null if the menu item was deleted
                    // Snapshot of the item as it was when sold (name + price at that time)
                    CoffeeKuteeraApp.MenuItem snap = new CoffeeKuteeraApp.MenuItem(
                            itemId == null ? "-" : itemId,
                            rs.getString("item_name"), "", rs.getDouble("unit_price"), true);
                    linesByBill.computeIfAbsent(rs.getString("bill_no"), k -> new ArrayList<>())
                               .add(new CoffeeKuteeraApp.OrderLine(snap, rs.getInt("quantity")));
                }
            }

            // 2. the bills themselves
            String billSql = "SELECT * FROM bills ORDER BY created_at, LENGTH(bill_no), bill_no";
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(billSql)) {
                while (rs.next()) {
                    String no = rs.getString("bill_no");
                    bills.add(new CoffeeKuteeraApp.Bill(
                            no,
                            rs.getString("customer_name"),
                            rs.getDate("bill_date").toLocalDate(),
                            linesByBill.getOrDefault(no, new ArrayList<>()),
                            rs.getDouble("discount_percent"),
                            rs.getString("payment_method"),
                            rs.getString("status")));
                }
            }
        }
        return bills;
    }

    /** Next bill number to use, e.g. 1001 for an empty table. */
    public static int nextBillNumber() throws SQLException {
        String sql = "SELECT COALESCE(MAX(CAST(SUBSTRING(bill_no, 4) AS UNSIGNED)), 1000) + 1 FROM bills";
        try (Connection c = DBConnection.get();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 1001;
        }
    }

    /** Saves a bill and all its items in one transaction (all or nothing). */
    public static void insert(CoffeeKuteeraApp.Bill b) throws SQLException {
        String billSql = "INSERT INTO bills (bill_no, customer_name, bill_date, discount_percent, payment_method, status) "
                       + "VALUES (?,?,?,?,?,?)";
        String lineSql = "INSERT INTO bill_items (bill_no, item_id, item_name, unit_price, quantity) VALUES (?,?,?,?,?)";

        try (Connection c = DBConnection.get()) {
            c.setAutoCommit(false);
            try (PreparedStatement bp = c.prepareStatement(billSql);
                 PreparedStatement lp = c.prepareStatement(lineSql)) {

                bp.setString(1, b.billNo);
                bp.setString(2, b.customerName);
                bp.setDate(3, java.sql.Date.valueOf(b.date));
                bp.setDouble(4, b.discountPercent);
                bp.setString(5, b.paymentMethod);
                bp.setString(6, b.status);
                bp.executeUpdate();

                for (CoffeeKuteeraApp.OrderLine l : b.lines) {
                    lp.setString(1, b.billNo);
                    lp.setString(2, l.item.id);
                    lp.setString(3, l.item.name);
                    lp.setDouble(4, l.item.price);
                    lp.setInt(5, l.qty);
                    lp.addBatch();
                }
                lp.executeBatch();
                c.commit();
            } catch (SQLException ex) {
                c.rollback();
                throw ex;
            }
        }
    }

    public static void updateStatus(String billNo, String status) throws SQLException {
        try (Connection c = DBConnection.get();
             PreparedStatement ps = c.prepareStatement("UPDATE bills SET status = ? WHERE bill_no = ?")) {
            ps.setString(1, status);
            ps.setString(2, billNo);
            ps.executeUpdate();
        }
    }
}
