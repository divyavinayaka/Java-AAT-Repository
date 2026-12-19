-- Penny (student expense tracker) - MySQL schema
-- Run this whole script in MySQL Workbench with Ctrl+Shift+Enter.
-- NOTE: it DROPS and recreates the tables, so it is meant for first-time setup.
-- Do not re-run it later if you have data you want to keep.

CREATE DATABASE IF NOT EXISTS expense_tracker;
USE expense_tracker;

SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS goals, budgets, transactions, categories, users;
SET FOREIGN_KEY_CHECKS = 1;

CREATE TABLE users (
  id                 INT AUTO_INCREMENT PRIMARY KEY,
  username           VARCHAR(50)  NOT NULL UNIQUE,
  password_hash      VARCHAR(200) NOT NULL,          -- salt:sha256, never plain text
  display_name       VARCHAR(100) NOT NULL,
  monthly_income     DECIMAL(12,2) NOT NULL DEFAULT 0,
  monthly_budget     DECIMAL(12,2) NOT NULL DEFAULT 0,
  daily_limit        DECIMAL(12,2) NULL,             -- NULL = auto-calculate
  money_tip          VARCHAR(255) NOT NULL DEFAULT 'Small savings add up. You''re one step closer to your goals!',
  profile_configured BOOLEAN NOT NULL DEFAULT FALSE,
  created_at         TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE categories (
  id      INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL,
  name    VARCHAR(50) NOT NULL,
  UNIQUE (user_id, name),
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE transactions (
  id          INT AUTO_INCREMENT PRIMARY KEY,
  user_id     INT NOT NULL,
  description VARCHAR(200) NOT NULL,
  category    VARCHAR(50)  NOT NULL,
  amount      DECIMAL(12,2) NOT NULL CHECK (amount > 0),
  type        ENUM('Income','Expense') NOT NULL,
  txn_date    DATE NOT NULL,
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_user_date (user_id, txn_date)
);

CREATE TABLE goals (
  id      INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL,
  name    VARCHAR(100) NOT NULL,
  target  DECIMAL(12,2) NOT NULL,
  saved   DECIMAL(12,2) NOT NULL DEFAULT 0,
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- App login used by DBConnection.java
CREATE USER IF NOT EXISTS 'tracker'@'localhost' IDENTIFIED BY 'Tracker@123';
ALTER USER 'tracker'@'localhost' IDENTIFIED BY 'Tracker@123';
GRANT ALL PRIVILEGES ON expense_tracker.* TO 'tracker'@'localhost';
FLUSH PRIVILEGES;
