CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,
    password VARCHAR(255) NOT NULL,
    full_name VARCHAR(255), phone VARCHAR(255), address VARCHAR(255),
    enabled BIT(1) NOT NULL DEFAULT 1,
    role ENUM('ADMIN','USER') NOT NULL,
    created_at DATETIME(6),
    CONSTRAINT uq_users_username UNIQUE(username),
    CONSTRAINT uq_users_email UNIQUE(email)
);
CREATE TABLE categories (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description VARCHAR(255),
    CONSTRAINT uq_categories_name UNIQUE(name)
);
CREATE TABLE readers (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    current_borrowed INT NOT NULL DEFAULT 0,
    max_borrow_allowed INT NOT NULL DEFAULT 5,
    member_expiry DATE, member_since DATE,
    reader_code VARCHAR(255) NOT NULL,
    user_id BIGINT NOT NULL,
    CONSTRAINT uq_readers_code UNIQUE(reader_code),
    CONSTRAINT uq_readers_user UNIQUE(user_id),
    CONSTRAINT fk_readers_user FOREIGN KEY(user_id) REFERENCES users(id),
    CONSTRAINT ck_readers_counts CHECK(current_borrowed >= 0 AND max_borrow_allowed > 0)
);
CREATE TABLE books (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    author VARCHAR(255), available_copies INT NOT NULL DEFAULT 0,
    cover_image VARCHAR(255), description VARCHAR(255), isbn VARCHAR(255),
    price DECIMAL(12,2) NOT NULL DEFAULT 0,
    publish_date DATE, publisher VARCHAR(255),
    status ENUM('AVAILABLE','OUT_OF_STOCK','DISCONTINUED'),
    title VARCHAR(255) NOT NULL, total_copies INT NOT NULL DEFAULT 0,
    category_id BIGINT, borrow_fee DECIMAL(12,2) NOT NULL DEFAULT 0,
    CONSTRAINT fk_books_category FOREIGN KEY(category_id) REFERENCES categories(id),
    CONSTRAINT ck_books_counts CHECK(available_copies >= 0 AND total_copies >= available_copies),
    CONSTRAINT ck_books_money CHECK(price >= 0 AND borrow_fee >= 0)
);
CREATE TABLE borrow_records (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    receipt_code VARCHAR(255) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    status ENUM('PENDING','CONFIRMED','BORROWED','RETURNED','OVERDUE','REJECTED') NOT NULL,
    rejection_reason VARCHAR(255), borrow_date DATE, due_date DATE, return_date DATE,
    renew_count INT NOT NULL DEFAULT 0, last_renew_date DATE, notes VARCHAR(255),
    reader_id BIGINT NOT NULL, confirmed_by BIGINT, confirmed_at DATETIME(6),
    fine_amount DECIMAL(12,2) NOT NULL DEFAULT 0,
    CONSTRAINT uq_records_receipt UNIQUE(receipt_code),
    CONSTRAINT fk_records_reader FOREIGN KEY(reader_id) REFERENCES readers(id),
    CONSTRAINT fk_records_confirmer FOREIGN KEY(confirmed_by) REFERENCES users(id),
    CONSTRAINT ck_records_money CHECK(fine_amount >= 0),
    CONSTRAINT ck_records_renew CHECK(renew_count BETWEEN 0 AND 1)
);
CREATE TABLE borrow_details (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    borrow_record_id BIGINT NOT NULL, book_id BIGINT NOT NULL,
    quantity INT NOT NULL, borrow_fee DECIMAL(12,2) NOT NULL,
    CONSTRAINT uq_details_book UNIQUE(borrow_record_id,book_id),
    CONSTRAINT fk_details_record FOREIGN KEY(borrow_record_id) REFERENCES borrow_records(id),
    CONSTRAINT fk_details_book FOREIGN KEY(book_id) REFERENCES books(id),
    CONSTRAINT ck_details_quantity CHECK(quantity > 0),
    CONSTRAINT ck_details_money CHECK(borrow_fee >= 0)
);
CREATE INDEX ix_records_reader_status ON borrow_records(reader_id,status);
CREATE INDEX ix_records_created ON borrow_records(created_at);
CREATE INDEX ix_records_due ON borrow_records(status,due_date);
