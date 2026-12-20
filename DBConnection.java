import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Opens connections to the MySQL database.
 *
 * >>> EDIT DB_USER and DB_PASSWORD below to match your MySQL Workbench login. <<<
 */
public class DBConnection {

    private static final String DB_HOST     = "localhost";
    private static final int    DB_PORT     = 3306;
    private static final String DB_NAME     = "coffee_kuteera";
    private static final String DB_USER     = "root";
    private static final String DB_PASSWORD = "root123";

    private static final String URL = "jdbc:mysql://" + DB_HOST + ":" + DB_PORT + "/" + DB_NAME
            + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata";

    private DBConnection() {}

    /** Each DAO call opens its own short-lived connection (fine for a small app like this). */
    public static Connection get() throws SQLException {
        return DriverManager.getConnection(URL, DB_USER, DB_PASSWORD);
    }

    /** Called once at startup so problems show a clear message instead of failing later. */
    public static void testConnection() throws SQLException {
        try (Connection c = get()) {
            // connected OK
        }
    }
}
