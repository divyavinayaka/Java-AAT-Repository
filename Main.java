package penny;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Penny - Java Swing frontend. All data is stored in MySQL through the Database class. */
public class Main extends JFrame {
    private static final Color BG = new Color(255, 249, 240);
    private static final Color SIDEBAR = new Color(250, 237, 222);
    private static final Color BLUE = new Color(220, 238, 252);
    private static final Color PEACH = new Color(255, 222, 202);
    private static final Color PINK = new Color(246, 220, 234);
    private static final Color WHITE = new Color(255, 255, 255);
    private static final Color TEXT = new Color(54, 52, 49);
    private static final Color MUTED = new Color(133, 127, 119);
    private static final Color ORANGE = new Color(241, 163, 112);
    private static final Font NORMAL = new Font("SansSerif", Font.PLAIN, 14);
    private static final Font BOLD = new Font("SansSerif", Font.BOLD, 14);

    private final CardLayout rootCards = new CardLayout();
    private final JPanel root = new JPanel(rootCards);
    private final CardLayout authCards = new CardLayout();
    private final JPanel authPanel = new JPanel(authCards);
    private final CardLayout pageCards = new CardLayout();
    private final JPanel pagePanel = new JPanel(pageCards);
    private final List<Txn> transactions = new ArrayList<>();
    private final List<Goal> goals = new ArrayList<>();

    // Logged-in account (loaded from MySQL after login / register)
    private int userId = -1;
    private String accountUsername = "";
    private String displayName = "";
    private boolean profileConfigured = false;
    private double monthlyIncome = 0;
    private double monthlyBudget = 0;
    private double totalExpenses = 0;
    private final List<String> categories = new ArrayList<>(
            Arrays.asList("Food", "Transport", "Education", "Shopping", "Bills", "Entertainment", "Other"));
    private double customDailyLimit = -1; // -1 means auto-calculate from remaining budget
    private String moneyTip = "Small savings add up. You're one step closer to your goals!";

    private JLabel balanceLabel, incomeLabel, expenseLabel, budgetLabel, budgetPercentLabel, remainingLabel;
    private JProgressBar budgetProgress;
    private JLabel welcomeLabel;
    private String activePage = "Home";

    public Main() {
        super("penny ♡ — your little money diary");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1000, 700));
        setSize(1180, 800);
        setLocationRelativeTo(null);
        root.setBackground(BG);
        root.add(buildAuthScreen(), "AUTH");
        root.add(buildSetupScreen(), "SETUP");
        root.add(buildAppScreen(), "APP");
        setContentPane(root);
        rootCards.show(root, "AUTH");
    }

    // ---------------- Authentication ----------------
    private JPanel buildAuthScreen() {
        JPanel outer = new JPanel(new GridBagLayout());
        outer.setBackground(BG);
        JPanel card = roundedPanel(WHITE, 28);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setPreferredSize(new Dimension(520, 600));
        card.setBorder(new EmptyBorder(34, 38, 34, 38));

        JLabel brand = centeredLabel("penny ♡", 29, TEXT, true);
        JLabel tagline = centeredLabel("your little money diary", 15, MUTED, false);
        brand.setAlignmentX(Component.CENTER_ALIGNMENT);
        tagline.setAlignmentX(Component.CENTER_ALIGNMENT);
        card.add(Box.createVerticalStrut(22));
        card.add(brand);
        card.add(Box.createVerticalStrut(4));
        card.add(tagline);
        card.add(Box.createVerticalStrut(32));

        authPanel.setOpaque(false);
        authPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        authPanel.setMaximumSize(new Dimension(350, Integer.MAX_VALUE));
        authPanel.add(buildLoginForm(), "LOGIN");
        authPanel.add(buildRegisterForm(), "REGISTER");
        card.add(authPanel);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0; gbc.gridy = 0; gbc.anchor = GridBagConstraints.CENTER;
        outer.add(card, gbc);
        return outer;
    }

    private JPanel buildLoginForm() {
        JPanel p = formPanel();
        p.add(centeredLabel("Welcome back, bestie! ♡", 20, TEXT, true));
        p.add(Box.createVerticalStrut(20));
        JTextField username = inputField("Enter your username");
        JPasswordField password = new JPasswordField(); styleField(password); password.setEchoChar('•');
        addField(p, "Username", username); addField(p, "Password", password);
        JButton login = primaryButton("Log in");
        login.addActionListener(e -> {
            String u = username.getText().trim();
            String pw = new String(password.getPassword());
            if (u.isEmpty() || pw.isEmpty()) { showMessage("Please enter your username and password."); return; }
            try {
                Database.UserRow user = Database.login(u, pw);
                if (user == null) { showMessage("Username or password is incorrect."); return; }
                loadUserData(user);
                if (profileConfigured) enterApp(); else rootCards.show(root, "SETUP");
            } catch (Exception ex) { dbError(ex); }
        });
        login.setMaximumSize(new Dimension(320, 46));
        login.setPreferredSize(new Dimension(320, 46));
        login.setAlignmentX(Component.CENTER_ALIGNMENT);
        p.add(Box.createVerticalStrut(8)); p.add(login); p.add(Box.createVerticalStrut(15));
        JButton goRegister = linkButton("New here? Create an account");
        goRegister.addActionListener(e -> authCards.show(authPanel, "REGISTER"));
        p.add(goRegister);
        return p;
    }

    private JPanel buildRegisterForm() {
        JPanel p = formPanel();
        p.add(centeredLabel("Create your account ♡", 20, TEXT, true));
        p.add(Box.createVerticalStrut(18));
        JTextField name = inputField("Your name");
        JTextField username = inputField("Choose a username");
        JPasswordField password = new JPasswordField(); styleField(password); password.setEchoChar('•');
        JPasswordField confirm = new JPasswordField(); styleField(confirm); confirm.setEchoChar('•');
        addField(p, "Name", name); addField(p, "Username", username);
        addField(p, "Password", password); addField(p, "Confirm password", confirm);
        JButton create = primaryButton("Create account");
        create.addActionListener(e -> {
            String n = name.getText().trim(), u = username.getText().trim();
            String pw = new String(password.getPassword()), cpw = new String(confirm.getPassword());
            if (n.isEmpty() || u.isEmpty() || pw.isEmpty()) showMessage("Please fill in every field.");
            else if (pw.length() < 4) showMessage("Please use a password with at least 4 characters.");
            else if (!pw.equals(cpw)) showMessage("The passwords do not match.");
            else {
                try {
                    if (Database.usernameExists(u)) { showMessage("That username is already taken."); return; }
                    loadUserData(Database.createUser(u, pw, n));
                    rootCards.show(root, "SETUP");
                } catch (Exception ex) { dbError(ex); }
            }
        });
        create.setMaximumSize(new Dimension(320, 46));
        create.setPreferredSize(new Dimension(320, 46));
        create.setAlignmentX(Component.CENTER_ALIGNMENT);
        p.add(Box.createVerticalStrut(5)); p.add(create);
        JButton back = linkButton("Already have an account? Log in");
        back.addActionListener(e -> authCards.show(authPanel, "LOGIN"));
        p.add(Box.createVerticalStrut(10)); p.add(back);
        return p;
    }

    private JPanel buildSetupScreen() {
        JPanel outer = new JPanel(new GridBagLayout()); outer.setBackground(BG);
        JPanel card = roundedPanel(WHITE, 26); card.setPreferredSize(new Dimension(600, 540));
        card.setBorder(new EmptyBorder(34, 42, 34, 42)); card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.add(centeredLabel("Let's set up your money diary 🌷", 23, TEXT, true));
        card.add(Box.createVerticalStrut(8));
        card.add(centeredLabel("Tell Penny a little about your money.", 14, MUTED, false));
        card.add(Box.createVerticalStrut(24));
        JTextField income = inputField("e.g. 6000");
        JTextField budget = inputField("e.g. 4000");
        addField(card, "Monthly income / pocket money (₹)", income);
        addField(card, "Monthly spending budget (₹)", budget);
        card.add(Box.createVerticalStrut(22));
        JButton start = primaryButton("Continue to my dashboard");
        start.addActionListener(e -> {
            try {
                double inc = parseAmount(income.getText());
                double bud = parseAmount(budget.getText());
                if (inc < 0 || bud < 0) throw new NumberFormatException();
                monthlyIncome = inc; monthlyBudget = bud; profileConfigured = true;
                saveProfile();
                enterApp();
            } catch (SQLException ex) { dbError(ex);
            } catch (Exception ex) { showMessage("Please enter valid amounts. Use 0 if you do not want to set an amount yet."); }
        });
        start.setMaximumSize(new Dimension(360, 46));
        start.setPreferredSize(new Dimension(360, 46));
        start.setAlignmentX(Component.CENTER_ALIGNMENT);
        card.add(start);
        GridBagConstraints gbc = new GridBagConstraints(); gbc.gridx=0; gbc.gridy=0; outer.add(card, gbc);
        return outer;
    }

    // ---------------- Main application shell ----------------
    private JPanel buildAppScreen() {
        JPanel shell = new JPanel(new BorderLayout()); shell.setBackground(BG);
        shell.add(buildTopBar(), BorderLayout.NORTH);
        shell.add(buildSidebar(), BorderLayout.WEST);
        pagePanel.setBackground(BG);
        pagePanel.add(homePage(), "Home");
        pagePanel.add(historyPage(), "History");
        pagePanel.add(calendarPage(), "Calendar");
        pagePanel.add(insightsPage(), "Insights");
        pagePanel.add(savingsPage(), "Savings");
        pagePanel.add(settingsPage(), "Settings");
        JPanel main = new JPanel(new BorderLayout()); main.setBackground(BG);
        main.setBorder(new EmptyBorder(18, 12, 18, 18));
        main.add(pagePanel, BorderLayout.CENTER);
        shell.add(main, BorderLayout.CENTER);
        return shell;
    }

    private JPanel buildTopBar() {
        JPanel top = new JPanel(new BorderLayout()); top.setBackground(BG);
        top.setBorder(new EmptyBorder(9, 18, 12, 18));
        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0)); brand.setOpaque(false);
        JLabel icon = new JLabel("▣", SwingConstants.CENTER); icon.setFont(new Font("SansSerif", Font.BOLD, 25));
        icon.setOpaque(true); icon.setBackground(BLUE); icon.setForeground(TEXT); icon.setPreferredSize(new Dimension(52, 48));
        JPanel words = new JPanel(); words.setOpaque(false); words.setLayout(new BoxLayout(words, BoxLayout.Y_AXIS));
        words.add(label("penny ♡", 20, TEXT, true)); words.add(label("your little money diary", 14, MUTED, false));
        brand.add(icon); brand.add(words);
        JButton profile = softButton("♙", PINK); profile.addActionListener(e -> showPage("Settings"));
        top.add(brand, BorderLayout.WEST); top.add(profile, BorderLayout.EAST);
        JPanel wrap = new JPanel(new BorderLayout()); wrap.setBackground(BG); wrap.add(top, BorderLayout.CENTER);
        JSeparator sep = new JSeparator(); sep.setForeground(new Color(228,218,207)); wrap.add(sep, BorderLayout.SOUTH);
        return wrap;
    }

    private JPanel buildSidebar() {
        JPanel holder = new JPanel(new BorderLayout()); holder.setBackground(BG);
        holder.setBorder(new EmptyBorder(18, 12, 18, 8));
        JPanel side = roundedPanel(SIDEBAR, 20); side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBorder(new EmptyBorder(15, 10, 15, 10));
        JLabel menu = label("MENU", 13, new Color(95,83,70), true); menu.setBorder(new EmptyBorder(0, 3, 12, 0)); side.add(menu);
        String[] names = {"Home", "History", "Calendar", "Insights", "Savings", "Settings"};
        String[] icons = {"▦", "▤", "▦", "▥", "◎", "⚙"};
        for (int i=0;i<names.length;i++) {
            final String name = names[i];
            JButton b = new JButton(icons[i] + "    " + name);
            b.setFont(BOLD); b.setForeground(TEXT); b.setBackground(SIDEBAR); b.setHorizontalAlignment(SwingConstants.LEFT);
            b.setBorder(new EmptyBorder(12, 9, 12, 9)); b.setFocusPainted(false); b.setOpaque(true);
            b.setMaximumSize(new Dimension(160, 46)); b.setAlignmentX(Component.LEFT_ALIGNMENT);
            b.addActionListener(e -> showPage(name)); side.add(b); side.add(Box.createVerticalStrut(6));
        }
        holder.add(side, BorderLayout.NORTH); holder.setPreferredSize(new Dimension(164, 100));
        return holder;
    }

    private void enterApp() {
        welcomeLabel = null;
        rootCards.show(root, "APP");
        showPage("Home");
        refreshDynamicPages();
    }

    private void showPage(String page) {
        activePage = page;
        pageCards.show(pagePanel, page);
        setTitle("penny ♡ — " + page);
        // Highlight the current navigation item by updating the sidebar buttons.
        Component[] shellParts = ((JPanel)root.getComponent(2)).getComponents();
        if (shellParts.length > 1 && shellParts[1] instanceof JPanel) {
            JPanel sideHolder = (JPanel)shellParts[1];
            if (sideHolder.getComponentCount() > 0 && sideHolder.getComponent(0) instanceof JPanel) {
                JPanel side = (JPanel)sideHolder.getComponent(0);
                for (Component c : side.getComponents()) if (c instanceof JButton) {
                    JButton b=(JButton)c; boolean selected=b.getText().endsWith(page);
                    b.setBackground(selected ? new Color(255,246,235) : SIDEBAR);
                }
            }
        }
    }

    // ---------------- Pages ----------------
    private JPanel homePage() {
        JPanel body = verticalPage();
        body.add(header("Hey, bestie! ♡", "Ready to check on your money?"));

        JPanel balance = card(BLUE); balance.setLayout(new BoxLayout(balance, BoxLayout.Y_AXIS));
        balance.add(label("TOTAL BALANCE", 13, MUTED, false)); balance.add(Box.createVerticalStrut(7));
        balanceLabel = label("₹0", 31, new Color(46,60,75), true); balance.add(balanceLabel);
        balance.add(Box.createVerticalStrut(5)); balance.add(label("Your money, your pace. ✨", 14, new Color(100,121,137), false));
        body.add(fullWidth(balance)); body.add(Box.createVerticalStrut(10));

        JPanel totals = new JPanel(new GridLayout(1,2,12,0)); totals.setOpaque(false);
        totals.add(summaryCard("↗", "Income", "₹0", WHITE, new Color(112,165,139)));
        totals.add(summaryCard("♧", "Expenses", "₹0", PEACH, new Color(172,119,83)));
        body.add(fullWidth(totals)); body.add(Box.createVerticalStrut(12));

        JPanel budget = card(WHITE); budget.setLayout(new BoxLayout(budget, BoxLayout.Y_AXIS));
        JPanel bh = new JPanel(new BorderLayout()); bh.setOpaque(false);
        bh.add(label("Monthly budget  🌷", 21, TEXT, true), BorderLayout.WEST);
        budgetPercentLabel = label("0.0%", 13, MUTED, false); bh.add(budgetPercentLabel, BorderLayout.EAST);
        budget.add(bh); budget.add(Box.createVerticalStrut(13));
        budgetLabel = label("₹0 spent / ₹0 budget", 13, MUTED, false); budget.add(budgetLabel);
        budget.add(Box.createVerticalStrut(10));
        budgetProgress = new JProgressBar(0,100); budgetProgress.setValue(0); budgetProgress.setForeground(ORANGE);
        budgetProgress.setBackground(new Color(235,237,237)); budgetProgress.setBorderPainted(false); budgetProgress.setPreferredSize(new Dimension(100,12));
        budgetProgress.setMaximumSize(new Dimension(Integer.MAX_VALUE,12)); budget.add(budgetProgress);
        budget.add(Box.createVerticalStrut(9)); remainingLabel=label("Set your budget in Settings to get started.",14,MUTED,false); budget.add(remainingLabel);
        body.add(fullWidth(budget)); body.add(Box.createVerticalStrut(12));

        JPanel tip=card(PINK); tip.setLayout(new BoxLayout(tip,BoxLayout.Y_AXIS));
        tip.add(label("A little money tip ♡",21,TEXT,true)); tip.add(Box.createVerticalStrut(8));
        tip.add(label(moneyTip,14,new Color(112,91,105),false));
        body.add(fullWidth(tip)); body.add(Box.createVerticalStrut(12));

        JPanel recent=card(WHITE); recent.setLayout(new BorderLayout(0,10));
        JPanel rh=new JPanel(new BorderLayout()); rh.setOpaque(false); rh.add(label("Recent transactions",20,TEXT,true),BorderLayout.WEST);
        JButton all=linkButton("See all →"); all.addActionListener(e->showPage("History")); rh.add(all,BorderLayout.EAST);
        recent.add(rh,BorderLayout.NORTH); recent.add(recentTransactions(4),BorderLayout.CENTER);
        body.add(fullWidth(recent)); body.add(Box.createVerticalStrut(12));
        JButton add=primaryButton("＋  Add transaction"); add.addActionListener(e->addTransactionDialog());
        JPanel right=new JPanel(new FlowLayout(FlowLayout.RIGHT,0,0)); right.setOpaque(false); right.add(add); body.add(fullWidth(right));
        return wrapScrollable(body);
    }

    private JPanel summaryCard(String icon,String title,String amount,Color bg,Color accent) {
        JPanel p=card(bg); p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));
        p.add(label(icon,19,accent,true)); p.add(Box.createVerticalStrut(4)); p.add(label(title,14,MUTED,false));
        JLabel value=label(amount,23,TEXT,true); value.setName(title.toLowerCase()+"Value");
        if (title.equals("Income")) incomeLabel=value;
        if (title.equals("Expenses")) expenseLabel=value;
        p.add(Box.createVerticalStrut(3)); p.add(value); return p;
    }

    private JPanel historyPage() {
        JPanel body=verticalPage(); body.add(header("Your history ♡","Every little money moment, all in one place."));
        JPanel toolbar=new JPanel(new BorderLayout(10,0)); toolbar.setOpaque(false);
        JTextField search=inputField("Search transactions"); JComboBox<String> filter=new JComboBox<>(new String[]{"All transactions","Income","Expense"});
        toolbar.add(search,BorderLayout.CENTER); toolbar.add(filter,BorderLayout.EAST); body.add(fullWidth(toolbar)); body.add(Box.createVerticalStrut(12));
        JPanel list=card(WHITE); list.setLayout(new BorderLayout(0,10)); list.add(label("Transactions",20,TEXT,true),BorderLayout.NORTH);
        JPanel rows=new JPanel(); rows.setOpaque(false); rows.setLayout(new BoxLayout(rows,BoxLayout.Y_AXIS));
        Runnable reload=()->{rows.removeAll(); for(Txn t:transactions){boolean q= t.description.toLowerCase().contains(search.getText().toLowerCase()) || t.category.toLowerCase().contains(search.getText().toLowerCase()); String f=(String)filter.getSelectedItem(); if(q && (f.equals("All transactions")||f.equals(t.type))) rows.add(transactionRow(t));} if(transactions.isEmpty()) rows.add(emptyMessage("No transactions yet. Add your first income or expense.")); rows.revalidate(); rows.repaint();};
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){public void insertUpdate(javax.swing.event.DocumentEvent e){reload.run();}public void removeUpdate(javax.swing.event.DocumentEvent e){reload.run();}public void changedUpdate(javax.swing.event.DocumentEvent e){reload.run();}});
        filter.addActionListener(e->reload.run()); reload.run();
        JScrollPane scroll=new JScrollPane(rows); scroll.setBorder(null); scroll.getViewport().setBackground(WHITE); list.add(scroll,BorderLayout.CENTER);
        body.add(fullWidth(list)); body.add(Box.createVerticalStrut(10));
        JButton add=primaryButton("＋ Add transaction"); add.addActionListener(e->addTransactionDialog());
        JPanel right=new JPanel(new FlowLayout(FlowLayout.RIGHT)); right.setOpaque(false); right.add(add); body.add(fullWidth(right));
        return wrapScrollable(body);
    }

    private JPanel calendarPage() {
        JPanel body=verticalPage(); body.add(header("Your calendar ♡","See when your money comes in and goes out."));
        JPanel cal=card(WHITE); cal.setLayout(new BorderLayout(0,14));
        YearMonth month=YearMonth.now(); cal.add(label(month.getMonth()+" "+month.getYear(),21,TEXT,true),BorderLayout.NORTH);
        JPanel grid=new JPanel(new GridLayout(0,7,7,7)); grid.setOpaque(false);
        for(String d:new String[]{"Sun","Mon","Tue","Wed","Thu","Fri","Sat"}) grid.add(label(d,12,MUTED,true));
        int offset=month.atDay(1).getDayOfWeek().getValue()%7; for(int i=0;i<offset;i++)grid.add(new JLabel(""));
        for(int day=1;day<=month.lengthOfMonth();day++){ final int n=day; JButton b=softButton(String.valueOf(day),day==LocalDate.now().getDayOfMonth()?BLUE:new Color(255,250,245)); b.addActionListener(e->{StringBuilder s=new StringBuilder();for(Txn t:transactions)if(t.date.equals(LocalDate.of(month.getYear(),month.getMonth(),n)))s.append(t.description).append(" — ₹").append(money(t.amount)).append("\n");showMessage(s.length()==0?"No transactions recorded for this date.":s.toString());});grid.add(b); }
        cal.add(grid,BorderLayout.CENTER); body.add(fullWidth(cal)); body.add(Box.createVerticalStrut(10));
        body.add(fullWidth(noteCard("Your calendar","Your transactions will appear on their dates here.")));
        return wrapScrollable(body);
    }

    private JPanel insightsPage() {
        JPanel body=verticalPage(); body.add(header("Your insights ♡","A little look at your money habits."));
        double score=monthlyIncome<=0?0:Math.max(0,Math.min(100,100-(totalExpenses/monthlyIncome*100)));
        JPanel health=card(BLUE); health.setLayout(new BoxLayout(health,BoxLayout.Y_AXIS));
        health.add(label("FINANCIAL HEALTH SCORE",13,MUTED,true)); health.add(Box.createVerticalStrut(6));
        health.add(label(String.format("%.0f / 100",score),31,new Color(54,91,122),true));
        health.add(label("Calculated from your current income and expenses.",14,MUTED,false)); body.add(fullWidth(health)); body.add(Box.createVerticalStrut(12));
        JPanel pair=new JPanel(new GridLayout(1,2,12,0));pair.setOpaque(false);
        pair.add(metricCard("Daily spending limit", "₹"+money(dailyLimit()),"Based on remaining budget and days left",PEACH));
        pair.add(metricCard("Next month's estimate","₹"+money(totalExpenses),"Simple estimate from current spending",PINK));
        body.add(fullWidth(pair)); body.add(Box.createVerticalStrut(12));
        body.add(fullWidth(noteCard("Smart spending suggestions",suggestionText())));
        body.add(Box.createVerticalStrut(12)); body.add(fullWidth(noteCard("Spending summary", "Total income: ₹"+money(monthlyIncome)+"\nTotal expenses: ₹"+money(totalExpenses)+"\nRemaining budget: ₹"+money(Math.max(0,monthlyBudget-totalExpenses)))));
        return wrapScrollable(body);
    }

    private JPanel savingsPage() {
        JPanel body=verticalPage(); body.add(header("Little savings goals ♡","Small steps make lovely things happen."));
        if(goals.isEmpty()) body.add(fullWidth(emptyMessage("You haven't created a savings goal yet.")));
        for(Goal g:goals){JPanel c=card(g.color);c.setLayout(new BoxLayout(c,BoxLayout.Y_AXIS));c.add(label(g.name,19,TEXT,true));c.add(Box.createVerticalStrut(6));c.add(label("₹"+money(g.saved)+" saved of ₹"+money(g.target),14,MUTED,false));JProgressBar bar=new JProgressBar(0,100);bar.setValue((int)(g.target<=0?0:Math.min(100,g.saved/g.target*100)));bar.setForeground(ORANGE);bar.setBackground(new Color(238,235,231));bar.setBorderPainted(false);bar.setMaximumSize(new Dimension(Integer.MAX_VALUE,11));c.add(Box.createVerticalStrut(9));c.add(bar);body.add(fullWidth(c));body.add(Box.createVerticalStrut(10));}
        JButton create=primaryButton("＋ Create a savings goal");create.addActionListener(e->createGoal());JPanel r=new JPanel(new FlowLayout(FlowLayout.RIGHT));r.setOpaque(false);r.add(create);body.add(fullWidth(r));return wrapScrollable(body);
    }

    private JPanel settingsPage() {
        JPanel body = verticalPage();
        body.add(header("Your settings ♡", "Update your details, categories, and money preferences anytime."));

        // --- Profile ---
        JPanel profile = card(WHITE);
        profile.setLayout(new BoxLayout(profile, BoxLayout.Y_AXIS));
        profile.add(label("Profile details", 20, TEXT, true));
        profile.add(Box.createVerticalStrut(10));
        JTextField name = inputField(displayName);
        JTextField username = inputField(accountUsername);
        JPasswordField newPassword = new JPasswordField();
        styleField(newPassword);
        addField(profile, "Display name", name);
        addField(profile, "Username", username);
        addField(profile, "New password (leave blank to keep current)", newPassword);

        // --- Money & daily limit preferences ---
        JPanel money = card(WHITE);
        money.setLayout(new BoxLayout(money, BoxLayout.Y_AXIS));
        money.add(label("Money & dashboard preferences", 20, TEXT, true));
        money.add(Box.createVerticalStrut(10));
        JTextField income = inputField(String.valueOf(monthlyIncome));
        JTextField budget = inputField(String.valueOf(monthlyBudget));
        JTextField daily = inputField(customDailyLimit >= 0 ? String.valueOf(customDailyLimit) : "");
        JTextField tipField = inputField(moneyTip);
        addField(money, "Monthly income / pocket money (₹)", income);
        addField(money, "Monthly spending budget (₹)", budget);
        addField(money, "Daily spending limit (₹, blank = auto)", daily);
        addField(money, "Home page money tip", tipField);

        JButton save = primaryButton("Save changes");
        save.addActionListener(e -> {
            try {
                if (name.getText().trim().isEmpty() || username.getText().trim().isEmpty()) {
                    throw new IllegalArgumentException();
                }
                double ni = parseAmount(income.getText());
                double nb = parseAmount(budget.getText());
                if (ni < 0 || nb < 0) throw new IllegalArgumentException();

                String dailyText = daily.getText().trim();
                double nd = dailyText.isEmpty() ? -1 : parseAmount(dailyText);
                if (!dailyText.isEmpty() && nd < 0) throw new IllegalArgumentException();

                String newName = name.getText().trim();
                String newUser = username.getText().trim();
                String newPw = new String(newPassword.getPassword());
                String newTip = tipField.getText().trim().isEmpty() ? moneyTip : tipField.getText().trim();
                Database.saveProfile(userId, newUser, newPw.isEmpty() ? null : newPw, newName, ni, nb, nd, newTip, true);
                displayName = newName;
                accountUsername = newUser;
                monthlyIncome = ni;
                monthlyBudget = nb;
                customDailyLimit = nd;
                moneyTip = newTip;

                refreshDynamicPages();
                showMessage("Your settings have been updated! ♡");
            } catch (SQLException ex) {
                if (ex.getErrorCode() == 1062) showMessage("That username is already taken.");
                else dbError(ex);
            } catch (Exception ex) {
                showMessage("Please check your name, username, and amounts.");
            }
        });
        JPanel saveRow = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        saveRow.setOpaque(false);
        saveRow.add(save);

        // --- Categories manager ---
        JPanel catCard = card(WHITE);
        catCard.setLayout(new BoxLayout(catCard, BoxLayout.Y_AXIS));
        catCard.add(label("Manage categories", 20, TEXT, true));
        catCard.add(Box.createVerticalStrut(10));

        DefaultListModel<String> catModel = new DefaultListModel<>();
        for (String c : categories) catModel.addElement(c);
        JList<String> catList = new JList<>(catModel);
        catList.setFont(NORMAL);
        catList.setVisibleRowCount(5);
        JScrollPane catScroll = new JScrollPane(catList);
        catScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 130));
        catScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        catCard.add(catScroll);
        catCard.add(Box.createVerticalStrut(10));

        JTextField newCatField = inputField("");
        newCatField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        JPanel catActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        catActions.setOpaque(false);
        catActions.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton addCat = softButton("Add", BLUE);
        JButton renameCat = softButton("Rename", PEACH);
        JButton deleteCat = softButton("Delete", PINK);

        addCat.addActionListener(e -> {
            String c = newCatField.getText().trim();
            if (c.isEmpty()) {
                showMessage("Type a category name first.");
                return;
            }
            if (categories.contains(c)) {
                showMessage("That category already exists.");
                return;
            }
            try {
                Database.addCategory(userId, c);
                categories.add(c);
                catModel.addElement(c);
                newCatField.setText("");
            } catch (Exception ex) { dbError(ex); }
        });

        renameCat.addActionListener(e -> {
            int idx = catList.getSelectedIndex();
            String newName = newCatField.getText().trim();
            if (idx < 0 || newName.isEmpty()) {
                showMessage("Select a category and type its new name.");
                return;
            }
            if (categories.contains(newName)) {
                showMessage("That category already exists.");
                return;
            }
            String oldName = categories.get(idx);
            try {
                Database.renameCategory(userId, oldName, newName);
                categories.set(idx, newName);
                catModel.set(idx, newName);
                for (Txn t : transactions) {
                    if (t.category.equals(oldName)) t.category = newName;
                }
                newCatField.setText("");
                refreshDynamicPages();
            } catch (Exception ex) { dbError(ex); }
        });

        deleteCat.addActionListener(e -> {
            int idx = catList.getSelectedIndex();
            if (idx < 0) {
                showMessage("Select a category to delete.");
                return;
            }
            if (categories.size() <= 1) {
                showMessage("Keep at least one category.");
                return;
            }
            try {
                Database.deleteCategory(userId, categories.get(idx));
                categories.remove(idx);
                catModel.remove(idx);
            } catch (Exception ex) { dbError(ex); }
        });

        catCard.add(newCatField);
        catCard.add(Box.createVerticalStrut(8));
        catActions.add(addCat);
        catActions.add(renameCat);
        catActions.add(deleteCat);
        catCard.add(catActions);

        // --- Quick reset ---
        JPanel resetCard = card(WHITE);
        resetCard.setLayout(new BoxLayout(resetCard, BoxLayout.Y_AXIS));
        resetCard.add(label("Data actions", 20, TEXT, true));
        resetCard.add(Box.createVerticalStrut(8));
        JButton clearTxns = softButton("Clear all transactions", PINK);
        clearTxns.setAlignmentX(Component.LEFT_ALIGNMENT);
        clearTxns.addActionListener(e -> {
            int confirm = JOptionPane.showConfirmDialog(this,
                    "Delete all transactions and reset total expenses to ₹0?",
                    "Confirm reset", JOptionPane.YES_NO_OPTION);
            if (confirm == JOptionPane.YES_OPTION) {
                try {
                    Database.deleteAllTransactions(userId);
                    transactions.clear();
                    totalExpenses = 0;
                    refreshDynamicPages();
                } catch (Exception ex) { dbError(ex); }
            }
        });
        resetCard.add(clearTxns);

        body.add(fullWidth(profile));
        body.add(Box.createVerticalStrut(12));
        body.add(fullWidth(money));
        body.add(Box.createVerticalStrut(10));
        body.add(fullWidth(saveRow));
        body.add(Box.createVerticalStrut(12));
        body.add(fullWidth(catCard));
        body.add(Box.createVerticalStrut(12));
        body.add(fullWidth(resetCard));
        return wrapScrollable(body);
    }

    // ---------------- Transaction / goal actions ----------------
    private void addTransactionDialog() {
        JTextField desc=inputField(""); JTextField amount=inputField("");
        JComboBox<String> type=new JComboBox<>(new String[]{"Expense","Income"});
        JComboBox<String> category=new JComboBox<>(categories.toArray(new String[0]));
        JPanel form=new JPanel(new GridLayout(0,2,10,10));form.setBackground(BG);
        form.add(label("Description",13,TEXT,true));form.add(desc);form.add(label("Amount (₹)",13,TEXT,true));form.add(amount);form.add(label("Type",13,TEXT,true));form.add(type);form.add(label("Category",13,TEXT,true));form.add(category);
        int result=JOptionPane.showConfirmDialog(this,form,"Add a transaction ♡",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE);
        if(result==JOptionPane.OK_OPTION){try{String d=desc.getText().trim();double a=parseAmount(amount.getText());if(d.isEmpty()||a<=0)throw new IllegalArgumentException();String t=(String)type.getSelectedItem();String cat=(String)category.getSelectedItem();LocalDate today=LocalDate.now();double newIncome=t.equals("Income")?monthlyIncome+a:monthlyIncome;int id=Database.addTransaction(userId,d,cat,a,t,today,newIncome);Txn txn=new Txn(id,d,cat,a,t,today);transactions.add(0,txn);if(t.equals("Expense"))totalExpenses+=a;else monthlyIncome=newIncome;refreshDynamicPages();showMessage("Transaction added! ♡");}catch(SQLException ex){dbError(ex);}catch(Exception ex){showMessage("Enter a description and a valid amount greater than zero.");}}
    }

    private void createGoal(){JTextField n=inputField("");JTextField t=inputField("");JPanel f=new JPanel(new GridLayout(0,2,8,8));f.add(label("Goal name",13,TEXT,true));f.add(n);f.add(label("Target amount (₹)",13,TEXT,true));f.add(t);if(JOptionPane.showConfirmDialog(this,f,"Create a savings goal",JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION){try{if(n.getText().trim().isEmpty())throw new Exception();double target=parseAmount(t.getText());if(target<=0)throw new Exception();String gname=n.getText().trim();int gid=Database.addGoal(userId,gname,target);goals.add(new Goal(gid,gname,target,0,goals.size()%2==0?BLUE:PINK));showPage("Savings");refreshPage("Savings");}catch(SQLException ex){dbError(ex);}catch(Exception ex){showMessage("Enter a goal name and a valid target amount.");}}}

    private JPanel recentTransactions(int limit){JPanel p=new JPanel();p.setOpaque(false);p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));if(transactions.isEmpty())p.add(emptyMessage("No transactions yet. Add your first one to see it here."));else for(int i=0;i<Math.min(limit,transactions.size());i++)p.add(transactionRow(transactions.get(i)));return p;}
    private JPanel transactionRow(Txn t){JPanel row=new JPanel(new BorderLayout(12,0));row.setOpaque(false);row.setBorder(new EmptyBorder(9,2,9,2));JPanel d=new JPanel();d.setOpaque(false);d.setLayout(new BoxLayout(d,BoxLayout.Y_AXIS));d.add(label(t.description,14,TEXT,true));d.add(label(t.category+"  ·  "+t.date.format(DateTimeFormatter.ofPattern("dd MMM yyyy")),12,MUTED,false));JLabel a=label((t.type.equals("Income")?"+":"−")+"₹"+money(t.amount),14,t.type.equals("Income")?new Color(112,165,139):new Color(177,116,91),true);row.add(label(t.type.equals("Income")?"↗":"♡",19,ORANGE,true),BorderLayout.WEST);row.add(d,BorderLayout.CENTER);row.add(a,BorderLayout.EAST);return row;}

    // ---------------- Database helpers ----------------
    /** Copies the logged-in user's saved data from MySQL into the screen state. */
    private void loadUserData(Database.UserRow u) throws SQLException {
        userId = u.id();
        accountUsername = u.username();
        displayName = u.displayName();
        monthlyIncome = u.income();
        monthlyBudget = u.budget();
        customDailyLimit = u.dailyLimit();
        moneyTip = u.tip();
        profileConfigured = u.configured();
        categories.clear();
        categories.addAll(Database.loadCategories(userId));
        transactions.clear();
        goals.clear();
        totalExpenses = 0;
        for (Database.TxnRow r : Database.loadTransactions(userId)) {
            transactions.add(new Txn(r.id(), r.description(), r.category(), r.amount(), r.type(), r.date()));
            if (r.type().equals("Expense")) totalExpenses += r.amount();
        }
        int i = 0;
        for (Database.GoalRow g : Database.loadGoals(userId)) {
            goals.add(new Goal(g.id(), g.name(), g.target(), g.saved(), i++ % 2 == 0 ? BLUE : PINK));
        }
    }
    private void saveProfile() throws SQLException {
        Database.saveProfile(userId, accountUsername, null, displayName, monthlyIncome, monthlyBudget,
                customDailyLimit, moneyTip, profileConfigured);
    }
    private void dbError(Exception ex) {
        ex.printStackTrace();
        showMessage("Database error: " + ex.getMessage());
    }

    // ---------------- Helpers ----------------
    private JPanel formPanel(){
        JPanel p=new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));
        p.setAlignmentX(Component.CENTER_ALIGNMENT);
        p.setMaximumSize(new Dimension(340, Integer.MAX_VALUE));
        return p;
    }
    private void addField(JPanel p,String title,JComponent field){
        JPanel group = new JPanel();
        group.setOpaque(false);
        group.setLayout(new BoxLayout(group, BoxLayout.Y_AXIS));
        group.setAlignmentX(Component.CENTER_ALIGNMENT);
        group.setMaximumSize(new Dimension(320, 66));
        JLabel l=label(title,13,TEXT,true);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setPreferredSize(new Dimension(320,42));
        field.setMaximumSize(new Dimension(320,42));
        group.add(l);
        group.add(Box.createVerticalStrut(5));
        group.add(field);
        p.add(group);
        p.add(Box.createVerticalStrut(13));
    }
    private JTextField inputField(String text){JTextField f=new JTextField(text);styleField(f);return f;}
    private void styleField(JTextField f){f.setFont(NORMAL);f.setForeground(TEXT);f.setBackground(new Color(255,250,245));f.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(232,220,208)),new EmptyBorder(9,11,9,11)));f.setPreferredSize(new Dimension(200,42));}
    private JPanel verticalPage(){JPanel p=new JPanel();p.setBackground(BG);p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));p.setBorder(new EmptyBorder(2,2,18,2));return p;}
    private JPanel wrapScrollable(JPanel body){body.setAlignmentX(Component.LEFT_ALIGNMENT);JScrollPane s=new JScrollPane(body);s.setBorder(null);s.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);s.getViewport().setBackground(BG);s.setBackground(BG);return new JPanel(new BorderLayout()){ {setBackground(BG);add(s,BorderLayout.CENTER);} };}
    private <T extends JComponent> T fullWidth(T c){c.setAlignmentX(Component.LEFT_ALIGNMENT);c.setMaximumSize(new Dimension(Integer.MAX_VALUE,c.getMaximumSize().height));return c;}
    private JPanel header(String title,String subtitle){JPanel h=new JPanel();h.setOpaque(false);h.setLayout(new BoxLayout(h,BoxLayout.Y_AXIS));h.setAlignmentX(Component.LEFT_ALIGNMENT);h.setBorder(new EmptyBorder(3,2,16,2));h.add(label(title,25,TEXT,true));h.add(Box.createVerticalStrut(5));h.add(label(subtitle,14,MUTED,false));return fullWidth(h);}
    private JPanel card(Color color){JPanel p=roundedPanel(color,20);p.setBorder(new EmptyBorder(17,17,17,17));p.setAlignmentX(Component.LEFT_ALIGNMENT);return p;}
    private JPanel roundedPanel(Color color,int radius){return new RoundedPanel(color,radius);}
    private JPanel noteCard(String title,String text){JPanel p=card(WHITE);p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));JLabel titleLabel=label(title,19,TEXT,true);titleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);p.add(titleLabel);p.add(Box.createVerticalStrut(8));JTextArea a=new JTextArea(text);a.setFont(NORMAL);a.setForeground(MUTED);a.setOpaque(false);a.setEditable(false);a.setLineWrap(true);a.setWrapStyleWord(true);a.setAlignmentX(Component.LEFT_ALIGNMENT);a.setRows(Math.max(2,text.split("\n").length));p.add(a);return p;}
    private JPanel metricCard(String title,String value,String sub,Color color){JPanel p=card(color);p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));p.add(label(title,15,MUTED,true));p.add(Box.createVerticalStrut(7));p.add(label(value,25,TEXT,true));p.add(label(sub,12,MUTED,false));return p;}
    private JPanel emptyMessage(String message){JPanel p=card(WHITE);p.add(label(message,14,MUTED,false));return p;}
    private JLabel label(String text,int size,Color color,boolean bold){JLabel l=new JLabel(text);l.setFont(new Font("SansSerif",bold?Font.BOLD:Font.PLAIN,size));l.setForeground(color);return l;}
    private JLabel centeredLabel(String text,int size,Color color,boolean bold){JLabel l=label(text,size,color,bold);l.setAlignmentX(Component.CENTER_ALIGNMENT);return l;}
    private JButton primaryButton(String text){JButton b=softButton(text,new Color(248,190,153));b.setFont(BOLD);b.setMaximumSize(new Dimension(Integer.MAX_VALUE,44));b.setAlignmentX(Component.LEFT_ALIGNMENT);return b;}
    private JButton softButton(String text,Color bg){JButton b=new JButton(text);b.setFont(BOLD);b.setForeground(TEXT);b.setBackground(bg);b.setFocusPainted(false);b.setBorder(new EmptyBorder(10,14,10,14));b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));return b;}
    private JButton linkButton(String text){JButton b=new JButton(text);b.setFont(new Font("SansSerif",Font.PLAIN,13));b.setForeground(new Color(139,105,83));b.setContentAreaFilled(false);b.setBorder(new EmptyBorder(5,5,5,5));b.setFocusPainted(false);b.setAlignmentX(Component.CENTER_ALIGNMENT);return b;}
    private void showMessage(String text){JOptionPane.showMessageDialog(this,text,"penny ♡",JOptionPane.INFORMATION_MESSAGE);}
    private double parseAmount(String s){return Double.parseDouble(s.trim().replace(",",""));}
    private String money(double n){return String.format("%,.2f",n);}
    private double dailyLimit(){if(customDailyLimit>=0)return customDailyLimit;if(monthlyBudget<=totalExpenses)return 0;int days=LocalDate.now().lengthOfMonth()-LocalDate.now().getDayOfMonth()+1;return (monthlyBudget-totalExpenses)/Math.max(1,days);}
    private String suggestionText(){if(transactions.isEmpty())return "Add a few expenses and Penny will suggest where you could save.";return "Review your recent spending and check whether any category can be reduced. Your suggestions will become more useful as you add transactions.";}

    private void refreshDynamicPages(){
        refreshPage(activePage);
    }
    private void updateSummaryValues(){
        if(balanceLabel!=null)balanceLabel.setText("₹"+money(monthlyIncome-totalExpenses));
        if(incomeLabel!=null)incomeLabel.setText("₹"+money(monthlyIncome));
        if(expenseLabel!=null)expenseLabel.setText("₹"+money(totalExpenses));
        if(budgetLabel!=null)budgetLabel.setText("₹"+money(totalExpenses)+" spent / ₹"+money(monthlyBudget));
        if(budgetProgress!=null){int pct=monthlyBudget<=0?0:(int)Math.min(100,totalExpenses/monthlyBudget*100);budgetProgress.setValue(pct);}
        if(budgetPercentLabel!=null)budgetPercentLabel.setText(String.format("%.1f%%",monthlyBudget<=0?0:totalExpenses/monthlyBudget*100));
        if(remainingLabel!=null)remainingLabel.setText(monthlyBudget<=0?"Set your budget in Settings to get started.":"You have ₹"+money(Math.max(0,monthlyBudget-totalExpenses))+" left!");
    }
    private void refreshPage(String name){
        pagePanel.removeAll(); pagePanel.add(homePage(),"Home"); pagePanel.add(historyPage(),"History");
        pagePanel.add(calendarPage(),"Calendar"); pagePanel.add(insightsPage(),"Insights");
        pagePanel.add(savingsPage(),"Savings"); pagePanel.add(settingsPage(),"Settings");
        pagePanel.revalidate(); pagePanel.repaint(); pageCards.show(pagePanel,activePage);
        updateSummaryValues();
    }

    private static class Txn{int id;String description,category,type;double amount;LocalDate date;Txn(int id,String d,String c,double a,String t,LocalDate dt){this.id=id;description=d;category=c;amount=a;type=t;date=dt;}}
    private static class Goal{int id;String name;double target,saved;Color color;Goal(int id,String n,double t,double s,Color c){this.id=id;name=n;target=t;saved=s;color=c;}}
    private static class RoundedPanel extends JPanel{private final int radius;RoundedPanel(Color c,int r){radius=r;setOpaque(false);setBackground(c);}protected void paintComponent(Graphics g){Graphics2D g2=(Graphics2D)g.create();g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g2.setColor(getBackground());g2.fillRoundRect(0,0,getWidth(),getHeight(),radius,radius);g2.dispose();super.paintComponent(g);}}

    public static void main(String[] args){SwingUtilities.invokeLater(()->{try{UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());}catch(Exception ignored){}new Main().setVisible(true);});}
}