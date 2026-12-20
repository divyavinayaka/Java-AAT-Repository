-- =====================================================================
--  COFFEE KUTEERA  -  MySQL schema + starter data
--  Run this whole file once in MySQL Workbench (lightning-bolt button).
--  WARNING: it DROPS and recreates the coffee_kuteera database,
--  so running it again resets everything to the starter data.
-- =====================================================================

DROP DATABASE IF EXISTS coffee_kuteera;
CREATE DATABASE coffee_kuteera CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE coffee_kuteera;

-- ---------------------------------------------------------------------
-- Shop details (always exactly one row, id = 1)
-- ---------------------------------------------------------------------
CREATE TABLE shop_settings (
    id       TINYINT      PRIMARY KEY,
    name     VARCHAR(100) NOT NULL,
    address  VARCHAR(255) NOT NULL,
    phone    VARCHAR(30)  NOT NULL,
    gst      VARCHAR(30)  NOT NULL,
    CONSTRAINT chk_single_row CHECK (id = 1)
);

-- ---------------------------------------------------------------------
-- Staff / manager accounts
-- ---------------------------------------------------------------------
CREATE TABLE users (
    username   VARCHAR(50)  PRIMARY KEY,
    password   VARCHAR(100) NOT NULL,
    full_name  VARCHAR(100) NOT NULL DEFAULT '',
    role       ENUM('MANAGER','STAFF') NOT NULL,
    phone      VARCHAR(30)  NOT NULL DEFAULT '',
    shift      VARCHAR(30)  NOT NULL DEFAULT '',
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- ---------------------------------------------------------------------
-- Menu categories (id keeps the order they were added in)
-- ---------------------------------------------------------------------
CREATE TABLE categories (
    category_id INT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(50) NOT NULL UNIQUE
);

-- ---------------------------------------------------------------------
-- Menu items
-- ---------------------------------------------------------------------
CREATE TABLE menu_items (
    item_id   VARCHAR(10)   PRIMARY KEY,          -- M01, M02, ...
    name      VARCHAR(100)  NOT NULL,
    category  VARCHAR(50)   NOT NULL,
    price     DECIMAL(10,2) NOT NULL CHECK (price >= 0),
    available BOOLEAN       NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_menu_category FOREIGN KEY (category)
        REFERENCES categories(name) ON UPDATE CASCADE ON DELETE RESTRICT
);

-- ---------------------------------------------------------------------
-- Bills (one row per order)
-- ---------------------------------------------------------------------
CREATE TABLE bills (
    bill_no          VARCHAR(20)  PRIMARY KEY,    -- CK-1001, CK-1002, ...
    customer_name    VARCHAR(100) NOT NULL DEFAULT 'Walk-in Customer',
    bill_date        DATE         NOT NULL,
    discount_percent DECIMAL(5,2) NOT NULL DEFAULT 0,
    payment_method   ENUM('Cash','UPI')      NOT NULL,
    status           ENUM('Paid','Pending')  NOT NULL DEFAULT 'Paid',
    created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_bills_date (bill_date)
);

-- ---------------------------------------------------------------------
-- Items inside each bill.
-- The item name and price are COPIED here at the time of sale, so old
-- bills stay correct even if a menu item is later renamed, repriced
-- or deleted (item_id becomes NULL if the menu item is deleted).
-- ---------------------------------------------------------------------
CREATE TABLE bill_items (
    line_id    INT AUTO_INCREMENT PRIMARY KEY,
    bill_no    VARCHAR(20)   NOT NULL,
    item_id    VARCHAR(10)   NULL,
    item_name  VARCHAR(100)  NOT NULL,
    unit_price DECIMAL(10,2) NOT NULL,
    quantity   INT           NOT NULL CHECK (quantity > 0),
    CONSTRAINT fk_line_bill FOREIGN KEY (bill_no)
        REFERENCES bills(bill_no) ON DELETE CASCADE,
    CONSTRAINT fk_line_item FOREIGN KEY (item_id)
        REFERENCES menu_items(item_id) ON DELETE SET NULL ON UPDATE CASCADE
);

-- ---------------------------------------------------------------------
-- Inventory (ingredients / supplies)
-- ---------------------------------------------------------------------
CREATE TABLE inventory (
    inventory_id  INT AUTO_INCREMENT PRIMARY KEY,
    name          VARCHAR(100)  NOT NULL UNIQUE,
    unit          VARCHAR(20)   NOT NULL,
    quantity      DECIMAL(10,2) NOT NULL DEFAULT 0,
    min_threshold DECIMAL(10,2) NOT NULL DEFAULT 0
);

-- =====================================================================
--  STARTER DATA (same as the original app)
--  Logins:  manager / admin123    staff / staff123    rohan / rohan123
-- =====================================================================
INSERT INTO shop_settings (id, name, address, phone, gst) VALUES
    (1, 'Coffee Kuteera', 'Banashankari, Bengaluru, Karnataka', '+91 98450 12345', '29ABCDE1234F1Z5');

INSERT INTO users (username, password, full_name, role, phone, shift) VALUES
    ('manager', 'admin123', '',             'MANAGER', '98450 11223', 'Full Day'),
    ('staff',   'staff123', 'Meera Nair',   'STAFF',   '98450 44556', 'Morning'),
    ('rohan',   'rohan123', 'Rohan Shetty', 'STAFF',   '98450 77889', 'Evening');

INSERT INTO categories (name) VALUES
    ('Coffee'), ('Cold Drinks'), ('Non-Coffee'), ('Snacks'), ('Desserts');

INSERT INTO menu_items (item_id, name, category, price, available) VALUES
    ('M01', 'Cappuccino',       'Coffee',      150, TRUE),
    ('M02', 'Filter Coffee',    'Coffee',       80, TRUE),
    ('M03', 'Espresso',         'Coffee',      110, TRUE),
    ('M04', 'Cafe Latte',       'Coffee',      140, TRUE),
    ('M05', 'Hot Mocha',        'Coffee',      170, TRUE),
    ('M06', 'Cold Coffee',      'Cold Drinks', 150, TRUE),
    ('M07', 'Iced Americano',   'Cold Drinks', 130, TRUE),
    ('M08', 'Masala Chai',      'Non-Coffee',   60, TRUE),
    ('M09', 'Hot Chocolate',    'Non-Coffee',  160, TRUE),
    ('M10', 'Butter Croissant', 'Snacks',      120, TRUE),
    ('M11', 'Veg Puff',         'Snacks',       50, TRUE),
    ('M12', 'Tiramisu Slice',   'Desserts',    210, TRUE);

INSERT INTO inventory (name, unit, quantity, min_threshold) VALUES
    ('Coffee Beans (Arabica)', 'kg',     4.5,  2.0),
    ('Coffee Powder (Filter)', 'kg',     1.2,  1.5),
    ('Full Cream Milk',        'litres', 18.0, 10.0),
    ('Sugar',                  'kg',     6.0,  3.0),
    ('Paper Cups (250ml)',     'pcs',    85,   100),
    ('Cocoa Powder',           'kg',     1.8,  1.0);

-- Quick check after running:  SELECT * FROM menu_items;
