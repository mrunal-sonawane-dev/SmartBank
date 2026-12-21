-- ============================================================
--  SmartBank - Oracle setup script
--  Run as user BATCH58 (SQL Developer: open file -> Run Script F5)
-- ============================================================

-- ---------- 1. Clean up (safe to re-run) ----------
BEGIN EXECUTE IMMEDIATE 'DROP TABLE transactions CASCADE CONSTRAINTS PURGE'; EXCEPTION WHEN OTHERS THEN NULL; END;
/
BEGIN EXECUTE IMMEDIATE 'DROP TABLE account CASCADE CONSTRAINTS PURGE'; EXCEPTION WHEN OTHERS THEN NULL; END;
/
BEGIN EXECUTE IMMEDIATE 'DROP TABLE customer CASCADE CONSTRAINTS PURGE'; EXCEPTION WHEN OTHERS THEN NULL; END;
/
BEGIN EXECUTE IMMEDIATE 'DROP TABLE admin_user CASCADE CONSTRAINTS PURGE'; EXCEPTION WHEN OTHERS THEN NULL; END;
/
BEGIN EXECUTE IMMEDIATE 'DROP SEQUENCE seq_customer'; EXCEPTION WHEN OTHERS THEN NULL; END;
/
BEGIN EXECUTE IMMEDIATE 'DROP SEQUENCE seq_account'; EXCEPTION WHEN OTHERS THEN NULL; END;
/
BEGIN EXECUTE IMMEDIATE 'DROP SEQUENCE seq_txn'; EXCEPTION WHEN OTHERS THEN NULL; END;
/

-- ---------- 2. Sequences ----------
CREATE SEQUENCE seq_customer START WITH 1001   INCREMENT BY 1 NOCACHE;   -- CUST1001, CUST1002 ...
CREATE SEQUENCE seq_account  START WITH 100001 INCREMENT BY 1 NOCACHE;   -- SB100001, SB100002 ...
CREATE SEQUENCE seq_txn      START WITH 10001  INCREMENT BY 1 NOCACHE;   -- TXN10001, TXN10002 ...

-- ---------- 3. CUSTOMER table (Module 2) ----------
CREATE TABLE customer (
    customer_id   VARCHAR2(15)  PRIMARY KEY,
    name          VARCHAR2(60)  NOT NULL,
    dob           DATE          NOT NULL,
    mobile        VARCHAR2(10)  NOT NULL UNIQUE,
    email         VARCHAR2(100) NOT NULL UNIQUE,
    address       VARCHAR2(200) NOT NULL,
    aadhaar       VARCHAR2(12)  NOT NULL UNIQUE,
    pan           VARCHAR2(10)  NOT NULL UNIQUE,
    created_at    TIMESTAMP     DEFAULT SYSTIMESTAMP NOT NULL
);

-- ---------- 4. ACCOUNT table ----------
CREATE TABLE account (
    account_number VARCHAR2(15)  PRIMARY KEY,
    customer_id    VARCHAR2(15)  NOT NULL REFERENCES customer(customer_id),
    pin_hash       VARCHAR2(64)  NOT NULL,                 -- SHA-256 of the 4 digit PIN
    balance        NUMBER(14,2)  DEFAULT 0 NOT NULL,
    status         VARCHAR2(10)  DEFAULT 'ACTIVE' NOT NULL,
    opened_at      TIMESTAMP     DEFAULT SYSTIMESTAMP NOT NULL,
    CONSTRAINT chk_acc_balance CHECK (balance >= 0),
    CONSTRAINT chk_acc_status  CHECK (status IN ('ACTIVE','FROZEN','CLOSED'))
);

-- ---------- 5. TRANSACTIONS table ----------
CREATE TABLE transactions (
    txn_id         NUMBER        PRIMARY KEY,               -- shown in the app as TXN<number>
    account_number VARCHAR2(15)  NOT NULL REFERENCES account(account_number),
    txn_type       VARCHAR2(10)  NOT NULL,                  -- CREDIT / DEBIT
    category       VARCHAR2(10)  NOT NULL,                  -- DEPOSIT / WITHDRAW / TRANSFER
    amount         NUMBER(14,2)  NOT NULL,
    balance_after  NUMBER(14,2)  NOT NULL,
    description    VARCHAR2(200),
    status         VARCHAR2(10)  DEFAULT 'SUCCESS' NOT NULL,-- SUCCESS / FAILED
    txn_date       TIMESTAMP     DEFAULT SYSTIMESTAMP NOT NULL,
    CONSTRAINT chk_txn_type   CHECK (txn_type IN ('CREDIT','DEBIT')),
    CONSTRAINT chk_txn_cat    CHECK (category IN ('DEPOSIT','WITHDRAW','TRANSFER')),
    CONSTRAINT chk_txn_status CHECK (status IN ('SUCCESS','FAILED')),
    CONSTRAINT chk_txn_amount CHECK (amount > 0)
);
CREATE INDEX idx_txn_acc_id ON transactions(account_number, txn_id);
CREATE INDEX idx_txn_date   ON transactions(txn_date);

-- ---------- 6. ADMIN table (Module 10) ----------
CREATE TABLE admin_user (
    username      VARCHAR2(30)  PRIMARY KEY,
    password_hash VARCHAR2(64)  NOT NULL                    -- SHA-256
);

-- default admin  ->  username: admin   password: admin123
INSERT INTO admin_user (username, password_hash)
VALUES ('admin', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9');

COMMIT;

-- ---------- 7. Check ----------
SELECT table_name FROM user_tables
 WHERE table_name IN ('CUSTOMER','ACCOUNT','TRANSACTIONS','ADMIN_USER');
