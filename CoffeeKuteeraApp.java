import javax.swing.*; // main UI components
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*; // Handles colors , fonts , layouts 
import java.awt.event.*; // Handles buttons and clicking 
import java.awt.geom.RoundRectangle2D;
import java.io.File;
import java.io.InputStream; 
import java.sql.SQLException;
import java.text.DecimalFormat;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

public class CoffeeKuteeraApp extends JFrame {

    // --- Theme Palette ---
    static final Color TEXT_DARK    = new Color(0x2B, 0x1B, 0x12); // Darker brown for wordings
    static final Color TEXT_MUTED   = new Color(0x63, 0x48, 0x3A);
    static final Color COFFEE_BROWN = new Color(0x4E, 0x34, 0x26);
    static final Color MOCHA        = new Color(0x8B, 0x62, 0x49);
    static final Color LATTE        = new Color(0xDF, 0xC7, 0xAD);
    static final Color CREAM        = new Color(0xF6, 0xEF, 0xE6);
    static final Color WHITE        = new Color(0xFF, 0xFF, 0xFF);
    static final Color PAID_GREEN   = new Color(0x2E, 0x7D, 0x32);
    static final Color PENDING_AMB  = new Color(0xA6, 0x5E, 0x00);
    static final Color ALERT_RED    = new Color(0xA6, 0x32, 0x28);
    static final Color ALERT_BG     = new Color(0xFD, 0xEC, 0xEA);

    static final DecimalFormat INR = new DecimalFormat("#,##0");
    static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy");

    static boolean brandFontIsStaticWeighted = false;
    static Font sourGummyBaseFont = loadSourGummyFont();
//sourgummyfont
    static Font loadSourGummyFont() {
        // Priority order for upright (non-italic) Sour Gummy (Weight ~664, Width 100)
        String[] fontPaths = {
            "fonts/SourGummy-Bold.ttf",
            "fonts/SourGummy-SemiBold.ttf",
            "fonts/SourGummy_100pt-Bold.ttf",
            "fonts/SourGummy_100pt-SemiBold.ttf",
            "fonts/SourGummy[wdth,wght].ttf",
            "fonts/SourGummy-Regular.ttf"
        };

        for (String path : fontPaths) {
            // 1. Try classpath
            try (InputStream is = CoffeeKuteeraApp.class.getResourceAsStream("/" + path)) {
                if (is != null) {
                    Font f = Font.createFont(Font.TRUETYPE_FONT, is);
                    GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(f);
                    brandFontIsStaticWeighted = path.toLowerCase().contains("bold") || path.toLowerCase().contains("semibold");
                    return f;
                }
            } catch (Exception ignored) {}

            // 2. Try local file inside project folder
            File fontFile = new File(path);
            if (fontFile.exists()) {
                try {
                    Font f = Font.createFont(Font.TRUETYPE_FONT, fontFile);
                    GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(f);
                    brandFontIsStaticWeighted = path.toLowerCase().contains("bold") || path.toLowerCase().contains("semibold");
                    return f;
                } catch (Exception ignored) {}
            }
        }

        // 3. Fallback to system-installed Sour Gummy or rounded/playful bold upright font
        String[] candidates = {"Sour Gummy", "Arial Rounded MT Bold", "Chalkboard SE", "Comic Sans MS", "SansSerif"};
        Set<String> available = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String name : candidates) {
            if (available.contains(name)) {
                brandFontIsStaticWeighted = false;
                return new Font(name, Font.BOLD, 32);
            }
        }
        return new Font("SansSerif", Font.BOLD, 32);
    }

    static Font brandFont(float size) {
        if (brandFontIsStaticWeighted) {
            return sourGummyBaseFont.deriveFont(Font.PLAIN, size);
        }
        return sourGummyBaseFont.deriveFont(Font.BOLD, size);
    }

    static Font uiFont(int style, int size) {
        return new Font("SansSerif", style, size);
    }

    static String rs(double amount) {
        return "₹" + INR.format(Math.round(amount));
    }

    // --- Data Models ---
    enum Role { MANAGER, STAFF }

    static class User {
        String username, password, fullName, phone, shift;
        Role role;
        User(String u, String p, String name, Role r, String phone, String shift) {
            this.username = u; this.password = p; this.fullName = name;
            this.role = r; this.phone = phone; this.shift = shift;
        }
    }

    static class MenuItem {
        String id, name, category;
        double price;
        boolean available;
        MenuItem(String id, String name, String category, double price, boolean available) {
            this.id = id; this.name = name; this.category = category;
            this.price = price; this.available = available;
        }
    }

    static class OrderLine {
        MenuItem item;
        int qty;
        OrderLine(MenuItem item, int qty) { this.item = item; this.qty = qty; }
        double lineTotal() { return item.price * qty; }
    }

    static class Bill {
        String billNo, customerName, paymentMethod, status; // status: "Paid" or "Pending"
        LocalDate date;
        List<OrderLine> lines;
        double discountPercent;

        Bill(String billNo, String customerName, LocalDate date, List<OrderLine> lines,
             double discountPercent, String paymentMethod, String status) {
            this.billNo = billNo;
            this.customerName = customerName;
            this.date = date;
            this.lines = new ArrayList<>(lines);
            this.discountPercent = discountPercent;
            this.paymentMethod = paymentMethod;
            this.status = status;
        }

        double subtotal() {
            double s = 0;
            for (OrderLine l : lines) s += l.lineTotal();
            return s;
        }

        double discountAmount() { return subtotal() * (discountPercent / 100.0); }
        double total() { return subtotal() - discountAmount(); }

        String itemsSummary() {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < lines.size(); i++) {
                OrderLine l = lines.get(i);
                sb.append(l.item.name).append(" × ").append(l.qty);
                if (i < lines.size() - 1) sb.append(", ");
            }
            return sb.toString();
        }
    }

    static class InventoryItem {
        String name, unit;
        double qty, minThreshold;
        InventoryItem(String name, String unit, double qty, double minThreshold) {
            this.name = name; this.unit = unit; this.qty = qty; this.minThreshold = minThreshold;
        }
        boolean isLow() { return qty <= minThreshold; }
    }

    // --- App State ---
    String shopName = "Coffee Kuteera";
    String shopAddress = "Banashankari, Bengaluru, Karnataka";
    String shopPhone = "+91 98450 12345";
    String shopGST = "29ABCDE1234F1Z5";

    List<User> users = new ArrayList<>();
    List<String> categories = new ArrayList<>();
    List<MenuItem> menuItems = new ArrayList<>();
    List<Bill> bills = new ArrayList<>();
    List<InventoryItem> inventory = new ArrayList<>();

    User currentUser = null;
    int billCounter = 1001;
    int menuCounter = 13;

    // Order cart state
    List<OrderLine> currentCart = new ArrayList<>();
    String activeCategoryFilter = "All Items";
    String selectedPaymentMethod = "UPI";

    // UI Containers
    CardLayout rootLayout = new CardLayout();
    JPanel rootPanel = new JPanel(rootLayout);
    JPanel appShell;
    CardLayout pageLayout = new CardLayout();
    JPanel pageContainer = new JPanel(pageLayout);
    JPanel sidebarPanel = new JPanel();
    Map<String, JButton> navButtons = new LinkedHashMap<>();

    public CoffeeKuteeraApp() {
        setTitle("COFFEE KUTEERA<3");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1280, 780);
        setMinimumSize(new Dimension(1100, 680));
        setLocationRelativeTo(null);

        try {
            loadFromDatabase();
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(null,
                    "Could not connect to the MySQL database.\n\n"
                  + "1. Make sure MySQL is running.\n"
                  + "2. Make sure you ran schema.sql in MySQL Workbench.\n"
                  + "3. Check DB_USER / DB_PASSWORD in DBConnection.java.\n"
                  + "4. Make sure the MySQL connector JAR is in the lib folder.\n\n"
                  + "Details: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
        UIManager.put("Label.foreground", TEXT_DARK);
        UIManager.put("OptionPane.background", CREAM);
        UIManager.put("Panel.background", CREAM);
        UIManager.put("OptionPane.messageForeground", TEXT_DARK);

        rootPanel.add(buildLoginScreen(), "LOGIN");
        setContentPane(rootPanel);
        rootLayout.show(rootPanel, "LOGIN");
    }

    /** Loads everything from MySQL once at startup. Later changes are saved to MySQL as they happen. */
    private void loadFromDatabase() throws SQLException {
        DBConnection.testConnection();

        String[] shop = SettingsDAO.load();
        if (shop != null) {
            shopName = shop[0];
            shopAddress = shop[1];
            shopPhone = shop[2];
            shopGST = shop[3];
        }

        users = UserDAO.getAll();
        categories = CategoryDAO.getAll();
        menuItems = MenuItemDAO.getAll();
        inventory = InventoryDAO.getAll();
        bills = BillDAO.getAll();

        menuCounter = MenuItemDAO.nextIdNumber();
        billCounter = BillDAO.nextBillNumber();
    }

    /** Shows a friendly message when a database save/load fails. */
    private void dbError(SQLException ex) {
        JOptionPane.showMessageDialog(this,
                "Database error: " + ex.getMessage(),
                "Database Error", JOptionPane.ERROR_MESSAGE);
    }

    // --- Custom Rounded Swing Components ---
    static class RoundedPanel extends JPanel {
        int radius;
        Color bgColor, borderColor;

        RoundedPanel(int radius, Color bgColor, Color borderColor) {
            this.radius = radius;
            this.bgColor = bgColor;
            this.borderColor = borderColor;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Shape s = new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
            g2.setColor(bgColor);
            g2.fill(s);
            if (borderColor != null) {
                g2.setColor(borderColor);
                g2.setStroke(new BasicStroke(1.2f));
                g2.draw(s);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    static JButton styledButton(String text, Color bg, Color fg, Color border) {
        JButton b = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getModel().isPressed() ? bg.darker() : bg);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                if (border != null) {
                    g2.setColor(border);
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        b.setFont(uiFont(Font.BOLD, 13));
        b.setForeground(fg);
        b.setContentAreaFilled(false);
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setOpaque(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(new EmptyBorder(10, 18, 10, 18));
        return b;
    }

    static JTextField styledField(String placeholder) {
        JTextField tf = new JTextField();
        tf.setFont(uiFont(Font.PLAIN, 13));
        tf.setForeground(TEXT_DARK);
        tf.setBackground(WHITE);
        tf.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(LATTE, 1, true),
                new EmptyBorder(8, 11, 8, 11)));
        tf.setToolTipText(placeholder);
        return tf;
    }

    static JPasswordField styledPassword() {
        JPasswordField pf = new JPasswordField();
        pf.setFont(uiFont(Font.PLAIN, 13));
        pf.setForeground(TEXT_DARK);
        pf.setBackground(WHITE);
        pf.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(LATTE, 1, true),
                new EmptyBorder(8, 11, 8, 11)));
        return pf;
    }

    static JTable createStyledTable(DefaultTableModel model) {
        JTable table = new JTable(model) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(COFFEE_BROWN);
                g2.setStroke(new BasicStroke(1.0f));
                TableColumnModel cm = getColumnModel();
                int x = 0;
                for (int i = 0; i < cm.getColumnCount() - 1; i++) {
                    x += cm.getColumn(i).getWidth();
                    g2.drawLine(x - 1, 0, x - 1, getHeight());
                }
                g2.dispose();
            }
        };
        styleTable(table);
        return table;
    }

    static JScrollPane styledTableScrollPane(JTable table, boolean hideScrollbars) {
        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(new LineBorder(COFFEE_BROWN, 1));
        sp.getViewport().setBackground(WHITE);
        sp.setBackground(WHITE);
        if (hideScrollbars) {
            sp.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
            sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            sp.getVerticalScrollBar().setUnitIncrement(16);
        }
        return sp;
    }

    static void styleTable(JTable table) {
        table.setFont(uiFont(Font.PLAIN, 13));
        table.setForeground(TEXT_DARK);
        table.setBackground(WHITE);
        table.setRowHeight(36);
        table.setShowGrid(true);
        table.setShowVerticalLines(true);
        table.setShowHorizontalLines(true);
        table.setGridColor(COFFEE_BROWN);
        table.setIntercellSpacing(new Dimension(1, 1));
        table.setSelectionBackground(new Color(0xEC, 0xDF, 0xCF));
        table.setSelectionForeground(TEXT_DARK);
        table.setFillsViewportHeight(true);

        DefaultTableCellRenderer cellRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object value,
                    boolean isSelected, boolean hasFocus, int row, int col) {
                super.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row, col);
                setBorder(new EmptyBorder(0, 14, 0, 10));
                setForeground(TEXT_DARK);
                setBackground(isSelected ? new Color(0xEC, 0xDF, 0xCF) : WHITE);
                return this;
            }
        };
        table.setDefaultRenderer(Object.class, cellRenderer);

        JTableHeader header = table.getTableHeader();
        header.setFont(uiFont(Font.BOLD, 13));
        header.setForeground(TEXT_DARK);
        header.setBackground(new Color(0xEF, 0xE3, 0xD4));
        header.setPreferredSize(new Dimension(0, 38));
        header.setBorder(new MatteBorder(0, 0, 1, 0, COFFEE_BROWN));
        header.setReorderingAllowed(false);
        header.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object value,
                    boolean isSelected, boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(tbl, value, false, false, row, col);
                lbl.setHorizontalAlignment(SwingConstants.CENTER);
                lbl.setFont(uiFont(Font.BOLD, 13));
                lbl.setForeground(TEXT_DARK);
                lbl.setBackground(new Color(0xEF, 0xE3, 0xD4));
                lbl.setOpaque(true);
                int right = (col < tbl.getColumnCount() - 1) ? 1 : 0;
                lbl.setBorder(new MatteBorder(0, 0, 1, right, COFFEE_BROWN));
                return lbl;
            }
        });
    }

    static JLabel pageTitle(String title, String subtitle) {
        if (subtitle == null || subtitle.trim().isEmpty()) {
            return new JLabel("<html><b style='font-size:18px;color:#2B1B12;'>" + title + "</b></html>");
        }
        return new JLabel("<html><b style='font-size:18px;color:#2B1B12;'>" + title +
                "</b><br><span style='font-size:11px;color:#63483A;'>" + subtitle + "</span></html>");
    }

    // --- 1. LOGIN & REGISTRATION SCREEN (Properly aligned with GridBagLayout) ---
    // loginscreen
    private JPanel buildLoginScreen() {
        JPanel bg = new JPanel(new GridBagLayout());
        bg.setBackground(CREAM);

        RoundedPanel card = new RoundedPanel(24, WHITE, LATTE);
        card.setLayout(new GridBagLayout());
        card.setBorder(new EmptyBorder(38, 36, 38, 36));
        card.setPreferredSize(new Dimension(490, 440));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // Brand title in upright Sour Gummy font (no italics, no subtitle)
        JLabel brand = new JLabel(shopName.toUpperCase() + "<3", SwingConstants.CENTER);
        brand.setFont(brandFont(32f));
        brand.setForeground(TEXT_DARK);
        gbc.gridy = 0;
        gbc.insets = new Insets(0, 0, 28, 0);
        card.add(brand, gbc);

        // Username label
        JLabel userLbl = new JLabel("Username");
        userLbl.setFont(uiFont(Font.BOLD, 13));
        userLbl.setForeground(TEXT_DARK);
        gbc.gridy = 1;
        gbc.insets = new Insets(0, 0, 6, 0);
        card.add(userLbl, gbc);

        // Username field
        JTextField userField = styledField("Username");
        userField.setPreferredSize(new Dimension(0, 40));
        gbc.gridy = 2;
        gbc.insets = new Insets(0, 0, 14, 0);
        card.add(userField, gbc);

        // Password label
        JLabel passLbl = new JLabel("Password");
        passLbl.setFont(uiFont(Font.BOLD, 13));
        passLbl.setForeground(TEXT_DARK);
        gbc.gridy = 3;
        gbc.insets = new Insets(0, 0, 6, 0);
        card.add(passLbl, gbc);

        // Password field
        JPasswordField passField = styledPassword();
        passField.setPreferredSize(new Dimension(0, 40));
        gbc.gridy = 4;
        gbc.insets = new Insets(0, 0, 8, 0);
        card.add(passField, gbc);

        // Error message label
        JLabel statusLbl = new JLabel(" ", SwingConstants.CENTER);
        statusLbl.setFont(uiFont(Font.PLAIN, 12));
        statusLbl.setForeground(ALERT_RED);
        gbc.gridy = 5;
        gbc.insets = new Insets(0, 0, 12, 0);
        card.add(statusLbl, gbc);

        // Sign In button
        JButton loginBtn = styledButton("Sign In", COFFEE_BROWN, WHITE, null);
        loginBtn.setPreferredSize(new Dimension(0, 42));
        gbc.gridy = 6;
        gbc.insets = new Insets(0, 0, 10, 0);
        card.add(loginBtn, gbc);

        // Register Staff button
        JButton regBtn = styledButton("Register Staff Account", CREAM, TEXT_DARK, LATTE);
        regBtn.setPreferredSize(new Dimension(0, 40));
        gbc.gridy = 7;
        gbc.insets = new Insets(0, 0, 0, 0);
        card.add(regBtn, gbc);

        Runnable doLogin = () -> {
            String u = userField.getText().trim();
            String p = new String(passField.getPassword()).trim();
            try {
                User usr = UserDAO.login(u, p);
                if (usr != null) {
                    currentUser = usr;
                    passField.setText("");
                    statusLbl.setText(" ");
                    launchWorkspace();
                    return;
                }
            } catch (SQLException ex) {
                dbError(ex);
                return;
            }
            statusLbl.setText("Invalid username or password.");
        };

        loginBtn.addActionListener(e -> doLogin.run());
        passField.addActionListener(e -> doLogin.run());
        regBtn.addActionListener(e -> showAddUserDialog(false));

        bg.add(card);
        return bg;
    }

    // --- WORKSPACE SHELL (NO PROFILE PHOTO, ROLE-BASED SIDEBAR, LOGOUT) ---
    private void launchWorkspace() {
        if (appShell != null) rootPanel.remove(appShell);

        appShell = new JPanel(new BorderLayout());
        appShell.setBackground(CREAM);

        sidebarPanel = new JPanel();
        sidebarPanel.setLayout(new BoxLayout(sidebarPanel, BoxLayout.Y_AXIS));
        sidebarPanel.setBackground(WHITE);
        sidebarPanel.setBorder(BorderFactory.createCompoundBorder(
                new MatteBorder(0, 0, 0, 1, LATTE),
                new EmptyBorder(18, 12, 18, 12)));
        sidebarPanel.setPreferredSize(new Dimension(212, 0));

        JLabel title = new JLabel(shopName.toUpperCase() + "<3", SwingConstants.CENTER);
        title.setFont(brandFont(16f));
        title.setForeground(TEXT_DARK);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel roleLbl = new JLabel(currentUser.role == Role.MANAGER ? "Manager Access" : "Staff Access",
                SwingConstants.CENTER);
        roleLbl.setFont(uiFont(Font.PLAIN, 11));
        roleLbl.setForeground(MOCHA);
        roleLbl.setAlignmentX(Component.CENTER_ALIGNMENT);

        sidebarPanel.add(title);
        sidebarPanel.add(Box.createVerticalStrut(4));
        if (currentUser.role == Role.STAFF && !currentUser.fullName.isEmpty()) {
            JLabel nameLbl = new JLabel(currentUser.fullName, SwingConstants.CENTER);
            nameLbl.setFont(uiFont(Font.BOLD, 12));
            nameLbl.setForeground(TEXT_DARK);
            nameLbl.setAlignmentX(Component.CENTER_ALIGNMENT);
            sidebarPanel.add(nameLbl);
        }
        sidebarPanel.add(roleLbl);
        sidebarPanel.add(Box.createVerticalStrut(18));

        navButtons.clear();
        pageContainer.removeAll();

        addNavPage("Dashboard", "DASHBOARD");
        addNavPage("Orders", "ORDERS");
        addNavPage("Billing", "BILLING");
        if (currentUser.role == Role.MANAGER) {
            addNavPage("Calendar", "CALENDAR"); // MANAGER ONLY
        }
        addNavPage("Menu", "MENU");
        addNavPage("Inventory", "INVENTORY");
        addNavPage("Reports", "REPORTS");
        if (currentUser.role == Role.MANAGER) {
            addNavPage("Staff", "STAFF");
        }
        addNavPage("Settings", "SETTINGS");

        sidebarPanel.add(Box.createVerticalGlue());

        JButton logoutBtn = styledButton("Logout", CREAM, TEXT_DARK, LATTE);
        logoutBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        logoutBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
        logoutBtn.addActionListener(e -> {
            currentUser = null;
            currentCart.clear();
            rootLayout.show(rootPanel, "LOGIN");
        });
        sidebarPanel.add(logoutBtn);

        refreshAllPages();
        showPage("DASHBOARD");

        appShell.add(sidebarPanel, BorderLayout.WEST);
        appShell.add(pageContainer, BorderLayout.CENTER);
        rootPanel.add(appShell, "WORKSPACE");
        rootLayout.show(rootPanel, "WORKSPACE");
    }

    private void addNavPage(String label, String key) {
        JButton btn = styledButton(label, WHITE, TEXT_DARK, null);
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        btn.setAlignmentX(Component.CENTER_ALIGNMENT);
        btn.addActionListener(e -> showPage(key));
        navButtons.put(key, btn);
        sidebarPanel.add(btn);
        sidebarPanel.add(Box.createVerticalStrut(4));
        pageContainer.add(new JPanel(), key);
    }
//staffsidebar
//staffnavigation
    private void showPage(String key) {
        for (Map.Entry<String, JButton> e : navButtons.entrySet()) {
            JButton b = e.getValue();
            boolean active = e.getKey().equals(key);
            b.setForeground(active ? WHITE : TEXT_DARK);
            b.putClientProperty("active", active);
            b.setUI(new javax.swing.plaf.basic.BasicButtonUI() {
                @Override
                public void paint(Graphics g, JComponent c) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    if (active) {
                        g2.setColor(COFFEE_BROWN);
                        g2.fillRoundRect(0, 0, c.getWidth(), c.getHeight(), 12, 12);
                    }
                    g2.dispose();
                    super.paint(g, c);
                }
            });
            b.repaint();
        }
        refreshPage(key);
        pageLayout.show(pageContainer, key);
    }

    private void refreshAllPages() {
        for (String key : navButtons.keySet()) {
            refreshPage(key);
        }
    }

    private void refreshPage(String key) {
        JPanel p;
        switch (key) {
            case "DASHBOARD": p = buildDashboardPage(); break;
            case "ORDERS":    p = buildOrdersPage(); break;
            case "BILLING":   p = buildBillingPage(); break;
            case "CALENDAR":  p = buildCalendarPage(); break;
            case "MENU":      p = buildMenuPage(); break;
            case "INVENTORY": p = buildInventoryPage(); break;
            case "REPORTS":   p = buildReportsPage(); break;
            case "STAFF":     p = buildStaffPage(); break;
            case "SETTINGS":  p = buildSettingsPage(); break;
            default:          p = new JPanel(); break;
        }
        pageContainer.add(p, key);
    }

    // --- Helper: Metric Card ---
    private RoundedPanel metricCard(String label, String value, String sub, Color valueColor) {
        RoundedPanel card = new RoundedPanel(18, WHITE, LATTE);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(new EmptyBorder(16, 18, 16, 18));

        JLabel l = new JLabel(label);
        l.setFont(uiFont(Font.BOLD, 12));
        l.setForeground(MOCHA);

        JLabel v = new JLabel(value);
        v.setFont(uiFont(Font.BOLD, 24));
        v.setForeground(valueColor);

        JLabel s = new JLabel(sub);
        s.setFont(uiFont(Font.PLAIN, 11));
        s.setForeground(TEXT_MUTED);

        card.add(l);
        card.add(Box.createVerticalStrut(6));
        card.add(v);
        card.add(Box.createVerticalStrut(4));
        card.add(s);
        return card;
    }

    // --- 2. DASHBOARD ---
    //staffdashboard
    private JPanel buildDashboardPage() {
        JPanel p = new JPanel(new BorderLayout(0, 16));
        p.setBackground(CREAM);
        p.setBorder(new EmptyBorder(22, 24, 22, 24));

        LocalDate today = LocalDate.now();
        double todaySales = 0, paidTotal = 0, pendingTotal = 0;
        int todayOrders = 0, billsPaidCount = 0;
        Map<String, Integer> todayItemCounts = new HashMap<>();

        for (Bill b : bills) {
            if (b.date.equals(today)) {
                todayOrders++;
                todaySales += b.total();
                if ("Paid".equals(b.status)) {
                    paidTotal += b.total();
                    billsPaidCount++;
                } else {
                    pendingTotal += b.total();
                }
                for (OrderLine l : b.lines) {
                    todayItemCounts.merge(l.item.name, l.qty, Integer::sum);
                }
            }
        }

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(pageTitle("Dashboard", "Today — " + today.format(DATE_FMT) + "  |  " + shopName), BorderLayout.WEST);
        p.add(top, BorderLayout.NORTH);

        // Main split: Left = stacked metric cards (one below another), Right = Popular items for the day
        JPanel mainSplit = new JPanel(new GridBagLayout());
        mainSplit.setOpaque(false);

        JPanel cardsCol = new JPanel(new GridLayout(4, 1, 0, 14));
        cardsCol.setOpaque(false);
        cardsCol.add(metricCard("Total Sales Today", rs(todaySales), "Gross billed amount", TEXT_DARK));
        cardsCol.add(metricCard("Total Orders Today", String.valueOf(todayOrders), "Completed & active orders", TEXT_DARK));
        cardsCol.add(metricCard("Total Bills Paid", rs(paidTotal), billsPaidCount + " bills settled today", PAID_GREEN));
        cardsCol.add(metricCard("Pending Payments", rs(pendingTotal), "Awaiting Cash / UPI", PENDING_AMB));

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.gridy = 0;
        gc.weightx = 0.58;
        gc.weighty = 1.0;
        gc.fill = GridBagConstraints.BOTH;
        gc.insets = new Insets(0, 0, 0, 16);
        mainSplit.add(cardsCol, gc);

        // Right side: Popular Coffee & Menu Items for the day
        RoundedPanel popCard = new RoundedPanel(18, WHITE, LATTE);
        popCard.setLayout(new BorderLayout(0, 12));
        popCard.setBorder(new EmptyBorder(18, 20, 18, 20));
        JLabel popTitle = new JLabel("Popular Coffee & Menu Items (Today)");
        popTitle.setFont(uiFont(Font.BOLD, 16));
        popTitle.setForeground(TEXT_DARK);
        popCard.add(popTitle, BorderLayout.NORTH);

        if (todayItemCounts.isEmpty()) {
            JLabel emptyLbl = new JLabel("<html><div style='text-align:center;color:#63483A;'>"
                    + "No items billed today yet.<br><br>"
                    + "Place an order to see today's popular items here.</div></html>",
                    SwingConstants.CENTER);
            emptyLbl.setFont(uiFont(Font.PLAIN, 13));
            popCard.add(emptyLbl, BorderLayout.CENTER);
        } else {
            DefaultTableModel popModel = new DefaultTableModel(new String[]{"Item", "Units Sold"}, 0) {
                public boolean isCellEditable(int r, int c) { return false; }
            };
            todayItemCounts.entrySet().stream()
                    .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                    .forEach(e -> popModel.addRow(new Object[]{e.getKey(), e.getValue() + " sold"}));
            JTable popTable = createStyledTable(popModel);
            popCard.add(styledTableScrollPane(popTable, false), BorderLayout.CENTER);
        }

        gc.gridx = 1;
        gc.weightx = 0.42;
        gc.insets = new Insets(0, 0, 0, 0);
        mainSplit.add(popCard, gc);

        p.add(mainSplit, BorderLayout.CENTER);
        return p;
    }

    // --- 3. ORDER MANAGEMENT ---
    //stafforder
    private JPanel buildOrdersPage() {
        JPanel p = new JPanel(new BorderLayout(32, 0));
        p.setBackground(CREAM);
        p.setBorder(new EmptyBorder(18, 22, 18, 22));

        JPanel left = new JPanel(new BorderLayout(0, 14));
        left.setOpaque(false);

        JPanel catBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        catBar.setOpaque(false);
        List<String> allCats = new ArrayList<>();
        allCats.add("All Items");
        allCats.addAll(categories);
        for (String cat : allCats) {
            boolean active = cat.equals(activeCategoryFilter);
            JButton cb = styledButton(cat, active ? COFFEE_BROWN : WHITE, active ? WHITE : TEXT_DARK, active ? null : LATTE);
            cb.addActionListener(e -> {
                activeCategoryFilter = cat;
                showPage("ORDERS");
            });
            catBar.add(cb);
        }
        left.add(catBar, BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(0, 3, 10, 10));
        grid.setOpaque(false);
        for (MenuItem mi : menuItems) {
            if (!mi.available) continue;
            if (!"All Items".equals(activeCategoryFilter) && !mi.category.equals(activeCategoryFilter)) continue;

            RoundedPanel card = new RoundedPanel(16, WHITE, LATTE);
            card.setLayout(new BorderLayout(0, 6));
            card.setBorder(new EmptyBorder(10, 14, 10, 14));

            JLabel catLbl = new JLabel(mi.category.toUpperCase());
            catLbl.setFont(uiFont(Font.BOLD, 10));
            catLbl.setForeground(MOCHA);

            JLabel nameLbl = new JLabel(mi.name);
            nameLbl.setFont(uiFont(Font.BOLD, 15));
            nameLbl.setForeground(TEXT_DARK);

            JLabel priceLbl = new JLabel(rs(mi.price));
            priceLbl.setFont(uiFont(Font.BOLD, 10));
            priceLbl.setForeground(MOCHA);

            JButton addBtn = styledButton("+ Add to Order", CREAM, TEXT_DARK, LATTE);
            addBtn.setBorder(new EmptyBorder(7, 14, 7, 14));
            addBtn.addActionListener(e -> {
                addToCart(mi);
                showPage("ORDERS");
            });

            JPanel info = new JPanel();
            info.setOpaque(false);
            info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
            info.add(catLbl);
            info.add(Box.createVerticalStrut(3));
            info.add(nameLbl);
            info.add(Box.createVerticalStrut(3));
            info.add(priceLbl);

            card.add(info, BorderLayout.CENTER);
            card.add(addBtn, BorderLayout.SOUTH);
            grid.add(card);
        }

        JScrollPane gridScroll = new JScrollPane(grid);
        gridScroll.setBorder(null);
        gridScroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        gridScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        gridScroll.getVerticalScrollBar().setUnitIncrement(16);
        gridScroll.getViewport().setBackground(CREAM);
        left.add(gridScroll, BorderLayout.CENTER);

        RoundedPanel right = new RoundedPanel(20, WHITE, LATTE);
        right.setPreferredSize(new Dimension(350, 0));
        right.setLayout(new BorderLayout(0, 12));
        right.setBorder(new EmptyBorder(18, 18, 18, 18));

        JPanel rightTop = new JPanel();
        rightTop.setOpaque(false);
        rightTop.setLayout(new BoxLayout(rightTop, BoxLayout.Y_AXIS));
        JLabel curTitle = new JLabel("Order Number: CK-" + billCounter);
        curTitle.setFont(uiFont(Font.BOLD, 17));
        curTitle.setForeground(TEXT_DARK);
        curTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel dateSub = new JLabel(LocalDate.now().format(DATE_FMT));
        dateSub.setFont(uiFont(Font.PLAIN, 12));
        dateSub.setForeground(MOCHA);
        dateSub.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel custLbl = new JLabel("Customer Name");
        custLbl.setFont(uiFont(Font.BOLD, 12));
        custLbl.setForeground(TEXT_DARK);
        custLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        JTextField custField = styledField("Walk-in Customer");
        custField.setText("Walk-in Customer");
        custField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        custField.setAlignmentX(Component.LEFT_ALIGNMENT);

        rightTop.add(curTitle);
        rightTop.add(Box.createVerticalStrut(3));
        rightTop.add(dateSub);
        rightTop.add(Box.createVerticalStrut(10));
        rightTop.add(custLbl);
        rightTop.add(Box.createVerticalStrut(4));
        rightTop.add(custField);
        right.add(rightTop, BorderLayout.NORTH);

        JPanel cartList = new JPanel();
        cartList.setOpaque(false);
        cartList.setLayout(new BoxLayout(cartList, BoxLayout.Y_AXIS));

        double subtotal = 0;
        for (OrderLine line : currentCart) {
            subtotal += line.lineTotal();
            JPanel row = new JPanel(new BorderLayout(6, 0));
            row.setOpaque(false);
            row.setBorder(new CompoundBorder(
                    new MatteBorder(0, 0, 1, 0, CREAM),
                    new EmptyBorder(6, 0, 6, 0)));
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));

            JLabel itemInfo = new JLabel("<html><b style='color:#2B1B12;'>" + line.item.name +
                    "</b><br><span style='color:#63483A;font-size:10px;'>" + rs(line.item.price) + " each</span></html>");
            JPanel qtyCtrl = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
            qtyCtrl.setOpaque(false);
            JButton minus = styledButton("-", CREAM, TEXT_DARK, LATTE);
            minus.setBorder(new EmptyBorder(2, 8, 2, 8));
            minus.addActionListener(e -> {
                line.qty--;
                if (line.qty <= 0) currentCart.remove(line);
                showPage("ORDERS");
            });
            JLabel qLbl = new JLabel(String.valueOf(line.qty));
            qLbl.setFont(uiFont(Font.BOLD, 13));
            JButton plus = styledButton("+", CREAM, TEXT_DARK, LATTE);
            plus.setBorder(new EmptyBorder(2, 8, 2, 8));
            plus.addActionListener(e -> {
                line.qty++;
                showPage("ORDERS");
            });
            JLabel linePrice = new JLabel(rs(line.lineTotal()));
            linePrice.setFont(uiFont(Font.BOLD, 12));
            linePrice.setForeground(TEXT_DARK);

            qtyCtrl.add(minus);
            qtyCtrl.add(qLbl);
            qtyCtrl.add(plus);
            qtyCtrl.add(Box.createHorizontalStrut(4));
            qtyCtrl.add(linePrice);

            row.add(itemInfo, BorderLayout.CENTER);
            row.add(qtyCtrl, BorderLayout.EAST);
            cartList.add(row);
        }
        if (currentCart.isEmpty()) {
            JLabel empty = new JLabel("Select items on the left to build an order.");
            empty.setFont(uiFont(Font.PLAIN, 12));
            empty.setForeground(TEXT_MUTED);
            cartList.add(empty);
        }

        JScrollPane cartScroll = new JScrollPane(cartList);
        cartScroll.setBorder(null);
        cartScroll.getViewport().setBackground(WHITE);
        right.add(cartScroll, BorderLayout.CENTER);

        JPanel rightBot = new JPanel();
        rightBot.setOpaque(false);
        rightBot.setLayout(new BoxLayout(rightBot, BoxLayout.Y_AXIS));

        JPanel divider = new JPanel();
        divider.setBackground(COFFEE_BROWN);
        divider.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        divider.setPreferredSize(new Dimension(0, 1));
        divider.setAlignmentX(Component.CENTER_ALIGNMENT);

        JPanel discRow = new JPanel(new BorderLayout(8, 0));
        discRow.setOpaque(false);
        discRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        discRow.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel discLbl = new JLabel("Discount (%)");
        discLbl.setFont(uiFont(Font.BOLD, 12));
        discLbl.setForeground(TEXT_DARK);

        JSpinner discSpin = new JSpinner(new SpinnerNumberModel(0, 0, 50, 5));
        discSpin.setBorder(new LineBorder(COFFEE_BROWN, 1, true));
        discSpin.getEditor().getComponent(0).setBackground(WHITE);
        discSpin.getEditor().getComponent(0).setForeground(TEXT_DARK);
        for (Component c : discSpin.getComponents()) {
            if (c instanceof JButton) {
                JButton ab = (JButton) c;
                ab.setBackground(COFFEE_BROWN);
                ab.setForeground(WHITE);
                ab.setBorder(new LineBorder(COFFEE_BROWN, 1));
            }
        }
        discRow.add(discLbl, BorderLayout.WEST);
        discRow.add(discSpin, BorderLayout.EAST);

        final double subVal = subtotal;
        JPanel totalsPanel = new JPanel();
        totalsPanel.setOpaque(false);
        totalsPanel.setLayout(new BoxLayout(totalsPanel, BoxLayout.Y_AXIS));
        totalsPanel.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel subLbl = new JLabel("Subtotal: " + rs(subVal), SwingConstants.CENTER);
        subLbl.setFont(uiFont(Font.PLAIN, 13));
        subLbl.setForeground(TEXT_MUTED);
        subLbl.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel totalLbl = new JLabel("TOTAL: " + rs(subVal), SwingConstants.CENTER);
        totalLbl.setFont(uiFont(Font.BOLD, 18));
        totalLbl.setForeground(TEXT_DARK);
        totalLbl.setAlignmentX(Component.CENTER_ALIGNMENT);

        totalsPanel.add(subLbl);
        totalsPanel.add(Box.createVerticalStrut(4));
        totalsPanel.add(totalLbl);

        discSpin.addChangeListener(e -> {
            double pct = ((Number) discSpin.getValue()).doubleValue();
            double net = subVal - (subVal * pct / 100.0);
            totalLbl.setText("TOTAL: " + rs(net));
        });

        JPanel payBtns = new JPanel(new GridLayout(1, 2, 8, 0));
        payBtns.setOpaque(false);
        payBtns.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        payBtns.setAlignmentX(Component.CENTER_ALIGNMENT);
        JButton cashBtn = styledButton("Cash", "Cash".equals(selectedPaymentMethod) ? COFFEE_BROWN : CREAM,
                "Cash".equals(selectedPaymentMethod) ? WHITE : TEXT_DARK, LATTE);
        JButton upiBtn = styledButton("UPI", "UPI".equals(selectedPaymentMethod) ? COFFEE_BROWN : CREAM,
                "UPI".equals(selectedPaymentMethod) ? WHITE : TEXT_DARK, LATTE);
        cashBtn.addActionListener(e -> { selectedPaymentMethod = "Cash"; showPage("ORDERS"); });
        upiBtn.addActionListener(e -> { selectedPaymentMethod = "UPI"; showPage("ORDERS"); });
        payBtns.add(cashBtn);
        payBtns.add(upiBtn);

        JComboBox<String> statusBox = new JComboBox<>(new String[]{"Paid", "Pending"});
        statusBox.setFont(uiFont(Font.PLAIN, 13));
        statusBox.setBackground(WHITE);
        statusBox.setForeground(TEXT_DARK);
        statusBox.setBorder(new LineBorder(COFFEE_BROWN, 1, true));
        statusBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        statusBox.setAlignmentX(Component.CENTER_ALIGNMENT);
        statusBox.setUI(new javax.swing.plaf.basic.BasicComboBoxUI() {
            @Override
            protected JButton createArrowButton() {
                JButton arrow = new JButton("▾");
                arrow.setFont(uiFont(Font.BOLD, 13));
                arrow.setForeground(WHITE);
                arrow.setBackground(COFFEE_BROWN);
                arrow.setBorder(new EmptyBorder(0, 8, 0, 8));
                arrow.setFocusPainted(false);
                arrow.setContentAreaFilled(true);
                return arrow;
            }
        });

        JButton billBtn = styledButton("Generate Bill", COFFEE_BROWN, WHITE, null);
        billBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        billBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
        billBtn.addActionListener(e -> {
            if (currentCart.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Please add at least one item.");
                return;
            }
            String cust = custField.getText().trim();
            if (cust.isEmpty()) cust = "Walk-in Customer";
            double disc = ((Number) discSpin.getValue()).doubleValue();
            Bill newBill = new Bill("CK-" + billCounter, cust, LocalDate.now(),
                    currentCart, disc, selectedPaymentMethod, (String) statusBox.getSelectedItem());
            try {
                BillDAO.insert(newBill);
            } catch (SQLException ex) {
                dbError(ex);
                return;
            }
            billCounter++;
            bills.add(newBill);
            currentCart.clear();
            showBillDetailsDialog(newBill);
            showPage("BILLING");
        });

        rightBot.add(divider);
        rightBot.add(Box.createVerticalStrut(10));
        rightBot.add(discRow);
        rightBot.add(Box.createVerticalStrut(10));
        rightBot.add(totalsPanel);
        rightBot.add(Box.createVerticalStrut(12));
        rightBot.add(payBtns);
        rightBot.add(Box.createVerticalStrut(8));
        rightBot.add(statusBox);
        rightBot.add(Box.createVerticalStrut(10));
        rightBot.add(billBtn);

        right.add(rightBot, BorderLayout.SOUTH);

        p.add(left, BorderLayout.CENTER);
        p.add(right, BorderLayout.EAST);
        return p;
    }

    private void addToCart(MenuItem item) {
        for (OrderLine l : currentCart) {
            if (l.item.id.equals(item.id)) {
                l.qty++;
                return;
            }
        }
        currentCart.add(new OrderLine(item, 1));
    }

    // --- 4. BILLING ---
    //staffbilling
    private JPanel buildBillingPage() {
        JPanel p = new JPanel(new BorderLayout(0, 14));
        p.setBackground(CREAM);
        p.setBorder(new EmptyBorder(22, 24, 22, 24));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(pageTitle("Billing & Payments", ""), BorderLayout.WEST);
        p.add(top, BorderLayout.NORTH);

        DefaultTableModel model = new DefaultTableModel(
                new String[]{"Bill No", "Date", "Customer", "Items", "Total", "Method", "Status"}, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        List<Bill> displayed = new ArrayList<>(bills);
        Collections.reverse(displayed);
        for (Bill b : displayed) {
            model.addRow(new Object[]{b.billNo, b.date.format(DATE_FMT), b.customerName,
                    b.itemsSummary(), rs(b.total()), b.paymentMethod, b.status});
        }
        JTable table = createStyledTable(model);
        table.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && table.getSelectedRow() >= 0) {
                    showBillDetailsDialog(displayed.get(table.getSelectedRow()));
                }
            }
        });

        RoundedPanel tableCard = new RoundedPanel(18, WHITE, LATTE);
        tableCard.setLayout(new BorderLayout());
        tableCard.setBorder(new EmptyBorder(12, 12, 12, 12));
        tableCard.add(styledTableScrollPane(table, false), BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.setOpaque(false);
        JButton viewBtn = styledButton("View Bill Details", CREAM, TEXT_DARK, LATTE);
        JButton markPaidBtn = styledButton("Mark as Paid", COFFEE_BROWN, WHITE, null);
        viewBtn.addActionListener(e -> {
            int r = table.getSelectedRow();
            if (r >= 0) showBillDetailsDialog(displayed.get(r));
        });
        markPaidBtn.addActionListener(e -> {
            int r = table.getSelectedRow();
            if (r >= 0) {
                Bill b = displayed.get(r);
                try {
                    BillDAO.updateStatus(b.billNo, "Paid");
                    b.status = "Paid";
                } catch (SQLException ex) {
                    dbError(ex);
                    return;
                }
                showPage("BILLING");
            }
        });
        actions.add(viewBtn);
        actions.add(markPaidBtn);

        p.add(tableCard, BorderLayout.CENTER);
        p.add(actions, BorderLayout.SOUTH);
        return p;
    }

    private void showBillDetailsDialog(Bill b) {
        StringBuilder sb = new StringBuilder();
        sb.append(shopName).append("\n").append(shopAddress).append("\n");
        sb.append("Phone: ").append(shopPhone).append("\n");
        sb.append("----------------------------------------\n");
        sb.append("Bill No : ").append(b.billNo).append("\n");
        sb.append("Date    : ").append(b.date.format(DATE_FMT)).append("\n");
        sb.append("Customer: ").append(b.customerName).append("\n");
        sb.append("----------------------------------------\n");
        for (OrderLine l : b.lines) {
            sb.append(String.format("%-20s %2dx  %s\n", l.item.name, l.qty, rs(l.lineTotal())));
        }
        sb.append("----------------------------------------\n");
        sb.append(String.format("Subtotal        : %s\n", rs(b.subtotal())));
        if (b.discountPercent > 0) {
            sb.append(String.format("Discount (%.0f%%)  : -%s\n", b.discountPercent, rs(b.discountAmount())));
        }
        sb.append(String.format("TOTAL           : %s\n", rs(b.total())));
        sb.append("Payment Method  : ").append(b.paymentMethod).append("\n");
        sb.append("Payment Status  : ").append(b.status).append("\n");

        JTextArea area = new JTextArea(sb.toString());
        area.setFont(new Font("Monospaced", Font.PLAIN, 13));
        area.setForeground(TEXT_DARK);
        area.setBackground(WHITE);
        area.setEditable(false);
        area.setBorder(new EmptyBorder(12, 14, 12, 14));
        JOptionPane.showMessageDialog(this, new JScrollPane(area),
                "Bill Details — " + b.billNo, JOptionPane.PLAIN_MESSAGE);
    }

    // --- 5. INTERACTIVE CALENDAR (MANAGER ONLY) ---
    private YearMonth calMonth = YearMonth.now();
    private LocalDate selectedCalDate = LocalDate.now();

    private JPanel buildCalendarPage() {
        JPanel p = new JPanel(new BorderLayout(16, 0));
        p.setBackground(CREAM);
        p.setBorder(new EmptyBorder(20, 22, 20, 22));

        RoundedPanel calCard = new RoundedPanel(18, WHITE, LATTE);
        calCard.setLayout(new BorderLayout(0, 12));
        calCard.setBorder(new EmptyBorder(16, 16, 16, 16));
        calCard.setPreferredSize(new Dimension(470, 0));

        JPanel nav = new JPanel(new BorderLayout());
        nav.setOpaque(false);
        JButton prev = styledButton("<", CREAM, TEXT_DARK, LATTE);
        JButton next = styledButton(">", CREAM, TEXT_DARK, LATTE);
        JLabel monthLbl = new JLabel(calMonth.getMonth().toString() + " " + calMonth.getYear(), SwingConstants.CENTER);
        monthLbl.setFont(uiFont(Font.BOLD, 16));
        monthLbl.setForeground(TEXT_DARK);
        prev.addActionListener(e -> { calMonth = calMonth.minusMonths(1); showPage("CALENDAR"); });
        next.addActionListener(e -> { calMonth = calMonth.plusMonths(1); showPage("CALENDAR"); });
        nav.add(prev, BorderLayout.WEST);
        nav.add(monthLbl, BorderLayout.CENTER);
        nav.add(next, BorderLayout.EAST);
        calCard.add(nav, BorderLayout.NORTH);

        JPanel daysGrid = new JPanel(new GridLayout(0, 7, 6, 6));
        daysGrid.setOpaque(false);
        String[] dNames = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
        for (String d : dNames) {
            JLabel dl = new JLabel(d, SwingConstants.CENTER);
            dl.setFont(uiFont(Font.BOLD, 12));
            dl.setForeground(MOCHA);
            daysGrid.add(dl);
        }

        LocalDate first = calMonth.atDay(1);
        int offset = first.getDayOfWeek().getValue() % 7;
        for (int i = 0; i < offset; i++) daysGrid.add(new JLabel(""));

        for (int day = 1; day <= calMonth.lengthOfMonth(); day++) {
            LocalDate d = calMonth.atDay(day);
            boolean hasBills = bills.stream().anyMatch(b -> b.date.equals(d));
            boolean isSel = d.equals(selectedCalDate);

            Color bg = isSel ? COFFEE_BROWN : (hasBills ? new Color(0xF1, 0xE3, 0xD3) : WHITE);
            Color fg = isSel ? WHITE : TEXT_DARK;
            JButton db = styledButton(hasBills ? day + " •" : String.valueOf(day), bg, fg, isSel ? null : LATTE);
            db.setBorder(new EmptyBorder(6, 4, 6, 4));
            db.addActionListener(e -> { selectedCalDate = d; showPage("CALENDAR"); });
            daysGrid.add(db);
        }
        calCard.add(daysGrid, BorderLayout.CENTER);

        JPanel right = new JPanel(new BorderLayout(0, 14));
        right.setOpaque(false);

        List<Bill> dayBills = new ArrayList<>();
        double daySales = 0, dayPaid = 0, dayPending = 0;
        for (Bill b : bills) {
            if (b.date.equals(selectedCalDate)) {
                dayBills.add(b);
                daySales += b.total();
                if ("Paid".equals(b.status)) dayPaid += b.total();
                else dayPending += b.total();
            }
        }

        JPanel hdr = new JPanel(new BorderLayout());
        hdr.setOpaque(false);
        hdr.add(pageTitle("Sales on " + selectedCalDate.format(DATE_FMT), ""), BorderLayout.WEST);
        right.add(hdr, BorderLayout.NORTH);

        JPanel sumRow = new JPanel(new GridLayout(1, 4, 10, 0));
        sumRow.setOpaque(false);
        sumRow.add(metricCard("Orders", String.valueOf(dayBills.size()), "That day", TEXT_DARK));
        sumRow.add(metricCard("Total Sales", rs(daySales), "Gross amount", TEXT_DARK));
        sumRow.add(metricCard("Paid", rs(dayPaid), "Settled", PAID_GREEN));
        sumRow.add(metricCard("Pending", rs(dayPending), "Unpaid", PENDING_AMB));

        DefaultTableModel dayModel = new DefaultTableModel(
                new String[]{"Customer", "Items Purchased", "Bill", "Payment"}, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        for (Bill b : dayBills) {
            dayModel.addRow(new Object[]{b.customerName, b.itemsSummary(), rs(b.total()), b.status});
        }
        JTable dayTable = createStyledTable(dayModel);
        dayTable.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                int r = dayTable.getSelectedRow();
                if (r >= 0) showBillDetailsDialog(dayBills.get(r));
            }
        });

        RoundedPanel tableWrap = new RoundedPanel(18, WHITE, LATTE);
        tableWrap.setLayout(new BorderLayout(0, 8));
        tableWrap.setBorder(new EmptyBorder(14, 14, 14, 14));
        JLabel tblHint = new JLabel("Click a bill row to view complete details.");
        tblHint.setFont(uiFont(Font.PLAIN, 12));
        tblHint.setForeground(MOCHA);
        tableWrap.add(tblHint, BorderLayout.NORTH);
        tableWrap.add(styledTableScrollPane(dayTable, false), BorderLayout.CENTER);

        JPanel rightMid = new JPanel(new BorderLayout(0, 12));
        rightMid.setOpaque(false);
        rightMid.add(sumRow, BorderLayout.NORTH);
        rightMid.add(tableWrap, BorderLayout.CENTER);
        right.add(rightMid, BorderLayout.CENTER);

        p.add(calCard, BorderLayout.WEST);
        p.add(right, BorderLayout.CENTER);
        return p;
    }

    // --- 6. MENU MANAGEMENT ---
    private JPanel buildMenuPage() {
        JPanel p = new JPanel(new BorderLayout(0, 14));
        p.setBackground(CREAM);
        p.setBorder(new EmptyBorder(22, 24, 22, 24));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(pageTitle("Menu Management", ""), BorderLayout.WEST);
        JButton addBtn = styledButton("+ Add Item", COFFEE_BROWN, WHITE, null);
        addBtn.addActionListener(e -> showAddMenuItemDialog());
        top.add(addBtn, BorderLayout.EAST);
        p.add(top, BorderLayout.NORTH);

        DefaultTableModel model = new DefaultTableModel(
                new String[]{"ID", "Item Name", "Category", "Price", "Status"}, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        for (MenuItem m : menuItems) {
            model.addRow(new Object[]{m.id, m.name, m.category, rs(m.price), m.available ? "Available" : "Unavailable"});
        }
        JTable table = createStyledTable(model);

        RoundedPanel card = new RoundedPanel(18, WHITE, LATTE);
        card.setLayout(new BorderLayout());
        card.setBorder(new EmptyBorder(12, 12, 12, 12));
        card.add(styledTableScrollPane(table, true), BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.setOpaque(false);
        JButton toggleBtn = styledButton("Toggle Availability", CREAM, TEXT_DARK, LATTE);
        JButton editBtn = styledButton("Edit Price/Name", CREAM, TEXT_DARK, LATTE);
        JButton delBtn = styledButton("Delete Item", ALERT_BG, ALERT_RED, ALERT_RED);

        toggleBtn.addActionListener(e -> {
            int r = table.getSelectedRow();
            if (r >= 0) {
                MenuItem m = menuItems.get(r);
                m.available = !m.available;
                try {
                    MenuItemDAO.update(m);
                } catch (SQLException ex) {
                    m.available = !m.available; // undo
                    dbError(ex);
                    return;
                }
                showPage("MENU");
            }
        });
        editBtn.addActionListener(e -> {
            int r = table.getSelectedRow();
            if (r >= 0) {
                MenuItem m = menuItems.get(r);
                String oldName = m.name;
                double oldPrice = m.price;
                String newName = JOptionPane.showInputDialog(this, "Edit item name:", m.name);
                if (newName != null && !newName.trim().isEmpty()) m.name = newName.trim();
                String newPrice = JOptionPane.showInputDialog(this, "Edit price (₹):", (int) m.price);
                try { if (newPrice != null) m.price = Double.parseDouble(newPrice.trim()); } catch (Exception ignored) {}
                try {
                    MenuItemDAO.update(m);
                } catch (SQLException ex) {
                    m.name = oldName;   // undo
                    m.price = oldPrice;
                    dbError(ex);
                }
                showPage("MENU");
            }
        });
        delBtn.addActionListener(e -> {
            int r = table.getSelectedRow();
            if (r >= 0) {
                try {
                    MenuItemDAO.delete(menuItems.get(r).id);
                    menuItems.remove(r);
                } catch (SQLException ex) {
                    dbError(ex);
                    return;
                }
                showPage("MENU");
            }
        });

        actions.add(toggleBtn);
        actions.add(editBtn);
        actions.add(delBtn);

        p.add(card, BorderLayout.CENTER);
        p.add(actions, BorderLayout.SOUTH);
        return p;
    }

    private void showAddMenuItemDialog() {
        JTextField nameF = styledField("Item name");
        JComboBox<String> catBox = new JComboBox<>(categories.toArray(new String[0]));
        JTextField priceF = styledField("Price in ₹");
        Object[] msg = {"Dish / Drink Name:", nameF, "Category:", catBox, "Price (₹):", priceF};
        int res = JOptionPane.showConfirmDialog(this, msg, "Add New Menu Item", JOptionPane.OK_CANCEL_OPTION);
        if (res == JOptionPane.OK_OPTION) {
            try {
                String n = nameF.getText().trim();
                double pr = Double.parseDouble(priceF.getText().trim());
                if (!n.isEmpty()) {
                    MenuItem newItem = new MenuItem(String.format("M%02d", menuCounter), n,
                            (String) catBox.getSelectedItem(), pr, true);
                    try {
                        MenuItemDAO.insert(newItem);
                    } catch (SQLException sqlEx) {
                        dbError(sqlEx);
                        return;
                    }
                    menuCounter++;
                    menuItems.add(newItem);
                    refreshAllPages();
                    JOptionPane.showMessageDialog(this, n + " added to menu!");
                }
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Please enter a valid price.");
            }
        }
    }

    // --- 7. INVENTORY ---
    //staffinventory
    private JPanel buildInventoryPage() {
        JPanel p = new JPanel(new BorderLayout(0, 14));
        p.setBackground(CREAM);
        p.setBorder(new EmptyBorder(22, 24, 22, 24));

        long lowCount = inventory.stream().filter(InventoryItem::isLow).count();
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(pageTitle("Inventory Management",
                "Track coffee beans, milk, sugar, cups & more.  |  Low-stock alerts: " + lowCount), BorderLayout.WEST);
        JButton addBtn = styledButton("+ Add Ingredient", COFFEE_BROWN, WHITE, null);
        addBtn.addActionListener(e -> {
            JTextField n = styledField("Name"), u = styledField("Unit"), q = styledField("Qty"), t = styledField("Min");
            Object[] m = {"Ingredient:", n, "Unit (kg/litres/pcs):", u, "Stock Qty:", q, "Low-stock alert at:", t};
            if (JOptionPane.showConfirmDialog(this, m, "Add Ingredient", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                try {
                    InventoryItem newInv = new InventoryItem(n.getText().trim(), u.getText().trim(),
                            Double.parseDouble(q.getText().trim()), Double.parseDouble(t.getText().trim()));
                    if (newInv.name.isEmpty()) {
                        JOptionPane.showMessageDialog(this, "Please enter an ingredient name.");
                        return;
                    }
                    InventoryDAO.insert(newInv);
                    inventory.add(newInv);
                    showPage("INVENTORY");
                } catch (NumberFormatException ex) {
                    JOptionPane.showMessageDialog(this, "Please enter valid numbers for quantity and alert level.");
                } catch (SQLException ex) {
                    dbError(ex);
                }
            }
        });
        top.add(addBtn, BorderLayout.EAST);
        p.add(top, BorderLayout.NORTH);

        DefaultTableModel model = new DefaultTableModel(
                new String[]{"Ingredient", "Current Stock", "Unit", "Min Alert Level", "Status"}, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        for (InventoryItem i : inventory) {
            model.addRow(new Object[]{i.name, i.qty, i.unit, i.minThreshold, i.isLow() ? "LOW STOCK" : "OK"});
        }
        JTable table = createStyledTable(model);

        RoundedPanel card = new RoundedPanel(18, WHITE, LATTE);
        card.setLayout(new BorderLayout());
        card.setBorder(new EmptyBorder(12, 12, 12, 12));
        card.add(styledTableScrollPane(table, false), BorderLayout.CENTER);

        JButton updateBtn = styledButton("Update Stock Quantity", COFFEE_BROWN, WHITE, null);
        updateBtn.addActionListener(e -> {
            int r = table.getSelectedRow();
            if (r >= 0) {
                InventoryItem item = inventory.get(r);
                String val = JOptionPane.showInputDialog(this, "New stock for " + item.name + " (" + item.unit + "):", item.qty);
                try {
                    if (val != null) {
                        double newQty = Double.parseDouble(val.trim());
                        InventoryDAO.updateQuantity(item.name, newQty);
                        item.qty = newQty;
                        showPage("INVENTORY");
                    }
                } catch (NumberFormatException ex) {
                    JOptionPane.showMessageDialog(this, "Please enter a valid number.");
                } catch (SQLException ex) {
                    dbError(ex);
                }
            }
        });
        JPanel bot = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bot.setOpaque(false);
        bot.add(updateBtn);

        p.add(card, BorderLayout.CENTER);
        p.add(bot, BorderLayout.SOUTH);
        return p;
    }

    // --- 8. REPORTS ---
    private JPanel buildReportsPage() {
        JPanel p = new JPanel(new BorderLayout(0, 16));
        p.setBackground(CREAM);
        p.setBorder(new EmptyBorder(22, 24, 22, 24));
        p.add(pageTitle("Sales Reports", "Daily, weekly & monthly revenue summary and pending payments."), BorderLayout.NORTH);

        LocalDate today = LocalDate.now();
        double daily = 0, weekly = 0, monthly = 0, totalRev = 0, pending = 0;
        Map<String, Integer> popular = new HashMap<>();

        for (Bill b : bills) {
            double t = b.total();
            totalRev += t;
            if ("Pending".equals(b.status)) pending += t;
            if (b.date.equals(today)) daily += t;
            if (!b.date.isBefore(today.minusDays(6))) weekly += t;
            if (b.date.getMonth() == today.getMonth() && b.date.getYear() == today.getYear()) monthly += t;
            for (OrderLine l : b.lines) popular.merge(l.item.name, l.qty, Integer::sum);
        }

        JPanel cards = new JPanel(new GridLayout(1, 4, 12, 0));
        cards.setOpaque(false);
        cards.add(metricCard("Daily Sales", rs(daily), "Today", TEXT_DARK));
        cards.add(metricCard("Weekly Sales", rs(weekly), "Last 7 days", TEXT_DARK));
        cards.add(metricCard("Monthly Sales", rs(monthly), today.getMonth().toString(), TEXT_DARK));
        cards.add(metricCard("Pending Payments", rs(pending), "Total unpaid", PENDING_AMB));

        DefaultTableModel model = new DefaultTableModel(new String[]{"Menu Item", "Total Quantity Sold"}, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        popular.entrySet().stream()
                .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                .forEach(e -> model.addRow(new Object[]{e.getKey(), e.getValue()}));
        JTable table = createStyledTable(model);

        RoundedPanel tblCard = new RoundedPanel(18, WHITE, LATTE);
        tblCard.setLayout(new BorderLayout(0, 8));
        tblCard.setBorder(new EmptyBorder(16, 16, 16, 16));
        JLabel l = new JLabel("Most Popular Items  (All-time Total Revenue: " + rs(totalRev) + ")");
        l.setFont(uiFont(Font.BOLD, 14));
        l.setForeground(TEXT_DARK);
        tblCard.add(l, BorderLayout.NORTH);
        tblCard.add(styledTableScrollPane(table, false), BorderLayout.CENTER);

        JPanel mid = new JPanel(new BorderLayout(0, 14));
        mid.setOpaque(false);
        mid.add(cards, BorderLayout.NORTH);
        mid.add(tblCard, BorderLayout.CENTER);
        p.add(mid, BorderLayout.CENTER);
        return p;
    }

    // --- 9. STAFF MANAGEMENT ---
    private JPanel buildStaffPage() {
        JPanel p = new JPanel(new BorderLayout(0, 14));
        p.setBackground(CREAM);
        p.setBorder(new EmptyBorder(22, 24, 22, 24));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(pageTitle("Staff Management", ""), BorderLayout.WEST);
        JButton addBtn = styledButton("+ Add Staff", COFFEE_BROWN, WHITE, null);
        addBtn.addActionListener(e -> { showAddUserDialog(true); showPage("STAFF"); });
        top.add(addBtn, BorderLayout.EAST);
        p.add(top, BorderLayout.NORTH);

        DefaultTableModel model = new DefaultTableModel(
                new String[]{"Full Name", "Username", "Role", "Phone", "Shift"}, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        for (User u : users) {
            if (u.role == Role.STAFF) {
                model.addRow(new Object[]{u.fullName, u.username, u.role.name(), u.phone, u.shift});
            }
        }
        JTable table = createStyledTable(model);

        RoundedPanel card = new RoundedPanel(18, WHITE, LATTE);
        card.setLayout(new BorderLayout());
        card.setBorder(new EmptyBorder(12, 12, 12, 12));
        card.add(styledTableScrollPane(table, false), BorderLayout.CENTER);

        p.add(card, BorderLayout.CENTER);
        return p;
    }

    private void showAddUserDialog(boolean allowManagerRole) {
        JTextField nameF = styledField("Full Name");
        JTextField userF = styledField("Username");
        JPasswordField passF = styledPassword();
        JTextField phoneF = styledField("Phone");
        JTextField shiftF = styledField("Morning / Evening");
        JComboBox<Role> roleBox = new JComboBox<>(allowManagerRole ? Role.values() : new Role[]{Role.STAFF});

        Object[] m = {"Full Name:", nameF, "Username:", userF, "Password:", passF,
                "Role:", roleBox, "Phone:", phoneF, "Shift:", shiftF};
        if (JOptionPane.showConfirmDialog(this, m, "Add Staff / Register Account", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
            String u = userF.getText().trim(), p = new String(passF.getPassword()).trim();
            if (!u.isEmpty() && !p.isEmpty()) {
                try {
                    if (UserDAO.exists(u)) {
                        JOptionPane.showMessageDialog(this, "Username '" + u + "' is already taken.");
                        return;
                    }
                    User newUser = new User(u, p, nameF.getText().trim(), (Role) roleBox.getSelectedItem(),
                            phoneF.getText().trim(), shiftF.getText().trim());
                    UserDAO.insert(newUser);
                    users.add(newUser);
                    JOptionPane.showMessageDialog(this, "Account created for " + u + "!");
                } catch (SQLException ex) {
                    dbError(ex);
                }
            }
        }
    }

    // --- 10. SETTINGS ---
    private JPanel buildSettingsPage() {
        JPanel p = new JPanel(new BorderLayout(0, 16));
        p.setBackground(CREAM);
        p.setBorder(new EmptyBorder(22, 24, 22, 24));
        p.add(pageTitle("Settings", currentUser.role == Role.MANAGER
                ? "Edit shop details, add new staff, add dishes/drinks, and manage categories."
                : "View shop details and update your account preferences."), BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(1, currentUser.role == Role.MANAGER ? 2 : 1, 16, 0));
        grid.setOpaque(false);

        RoundedPanel shopCard = new RoundedPanel(18, WHITE, LATTE);
        shopCard.setLayout(new BoxLayout(shopCard, BoxLayout.Y_AXIS));
        shopCard.setBorder(new EmptyBorder(18, 20, 18, 20));

        JLabel sTitle = new JLabel("Shop Details");
        sTitle.setFont(uiFont(Font.BOLD, 16));
        sTitle.setForeground(TEXT_DARK);
        sTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel sNameLbl = new JLabel("Shop Name:");
        sNameLbl.setFont(uiFont(Font.BOLD, 12));
        sNameLbl.setForeground(TEXT_DARK);
        sNameLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        JTextField sName = styledField("Shop Name");
        sName.setText(shopName);
        sName.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        sName.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel sAddrLbl = new JLabel("Address:");
        sAddrLbl.setFont(uiFont(Font.BOLD, 12));
        sAddrLbl.setForeground(TEXT_DARK);
        sAddrLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        JTextField sAddr = styledField("Address");
        sAddr.setText(shopAddress);
        sAddr.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        sAddr.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel sPhoneLbl = new JLabel("Phone:");
        sPhoneLbl.setFont(uiFont(Font.BOLD, 12));
        sPhoneLbl.setForeground(TEXT_DARK);
        sPhoneLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        JTextField sPhone = styledField("Phone");
        sPhone.setText(shopPhone);
        sPhone.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        sPhone.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel sGstLbl = new JLabel("GST Number:");
        sGstLbl.setFont(uiFont(Font.BOLD, 12));
        sGstLbl.setForeground(TEXT_DARK);
        sGstLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        JTextField sGst = styledField("GST");
        sGst.setText(shopGST);
        sGst.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        sGst.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton saveShop = styledButton("Save Shop Details", COFFEE_BROWN, WHITE, null);
        saveShop.setAlignmentX(Component.LEFT_ALIGNMENT);
        saveShop.addActionListener(e -> {
            try {
                SettingsDAO.save(sName.getText().trim(), sAddr.getText().trim(),
                        sPhone.getText().trim(), sGst.getText().trim());
            } catch (SQLException ex) {
                dbError(ex);
                return;
            }
            shopName = sName.getText().trim();
            shopAddress = sAddr.getText().trim();
            shopPhone = sPhone.getText().trim();
            shopGST = sGst.getText().trim();
            JOptionPane.showMessageDialog(this, "Shop details updated!");
            showPage("SETTINGS");
        });

        shopCard.add(sTitle);
        shopCard.add(Box.createVerticalStrut(12));
        shopCard.add(sNameLbl);
        shopCard.add(Box.createVerticalStrut(4));
        shopCard.add(sName);
        shopCard.add(Box.createVerticalStrut(10));
        shopCard.add(sAddrLbl);
        shopCard.add(Box.createVerticalStrut(4));
        shopCard.add(sAddr);
        shopCard.add(Box.createVerticalStrut(10));
        shopCard.add(sPhoneLbl);
        shopCard.add(Box.createVerticalStrut(4));
        shopCard.add(sPhone);
        shopCard.add(Box.createVerticalStrut(10));
        shopCard.add(sGstLbl);
        shopCard.add(Box.createVerticalStrut(4));
        shopCard.add(sGst);
        shopCard.add(Box.createVerticalStrut(16));
        shopCard.add(saveShop);
        shopCard.add(Box.createVerticalGlue());
        grid.add(shopCard);

        if (currentUser.role == Role.MANAGER) {
            RoundedPanel mgrCard = new RoundedPanel(18, WHITE, LATTE);
            mgrCard.setLayout(new BoxLayout(mgrCard, BoxLayout.Y_AXIS));
            mgrCard.setBorder(new EmptyBorder(18, 20, 18, 20));

            JLabel mTitle = new JLabel("Manager Quick Controls");
            mTitle.setFont(uiFont(Font.BOLD, 16));
            mTitle.setForeground(TEXT_DARK);
            mTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

            JButton addStaffBtn = styledButton("+ Add New Staff Account", COFFEE_BROWN, WHITE, null);
            addStaffBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            addStaffBtn.setPreferredSize(new Dimension(0, 40));
            addStaffBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
            addStaffBtn.addActionListener(e -> { showAddUserDialog(true); refreshAllPages(); });

            JButton addDishBtn = styledButton("+ Add New Dish / Drink", MOCHA, WHITE, null);
            addDishBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            addDishBtn.setPreferredSize(new Dimension(0, 40));
            addDishBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
            addDishBtn.addActionListener(e -> showAddMenuItemDialog());

            JLabel catTitle = new JLabel("Add New Category (e.g., Shakes, Bakery)");
            catTitle.setFont(uiFont(Font.BOLD, 12));
            catTitle.setForeground(TEXT_DARK);
            catTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

            JTextField newCatField = styledField("New category name");
            newCatField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
            newCatField.setPreferredSize(new Dimension(0, 38));
            newCatField.setAlignmentX(Component.LEFT_ALIGNMENT);

            JButton addCatBtn = styledButton("Add Category", CREAM, TEXT_DARK, LATTE);
            addCatBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
            addCatBtn.setPreferredSize(new Dimension(0, 38));
            addCatBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
            addCatBtn.addActionListener(e -> {
                String c = newCatField.getText().trim();
                if (!c.isEmpty() && !categories.contains(c)) {
                    try {
                        CategoryDAO.insert(c);
                    } catch (SQLException ex) {
                        dbError(ex);
                        return;
                    }
                    categories.add(c);
                    newCatField.setText("");
                    JOptionPane.showMessageDialog(this, "Category '" + c + "' added!");
                }
            });

            mgrCard.add(mTitle);
            mgrCard.add(Box.createVerticalStrut(14));
            mgrCard.add(addStaffBtn);
            mgrCard.add(Box.createVerticalStrut(10));
            mgrCard.add(addDishBtn);
            mgrCard.add(Box.createVerticalStrut(18));
            mgrCard.add(catTitle);
            mgrCard.add(Box.createVerticalStrut(6));
            mgrCard.add(newCatField);
            mgrCard.add(Box.createVerticalStrut(8));
            mgrCard.add(addCatBtn);
            mgrCard.add(Box.createVerticalGlue());
            grid.add(mgrCard);
        }

        p.add(grid, BorderLayout.CENTER);
        return p;
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new CoffeeKuteeraApp().setVisible(true));
    }
}
