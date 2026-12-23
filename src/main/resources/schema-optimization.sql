-- =======================================================================
-- ShopKart Production Performance Indexing & Schema Optimization Migration
-- Compatible with MySQL 8.0+ (uses standard CREATE INDEX; MySQL 8.0 does
-- NOT support CREATE INDEX IF NOT EXISTS — check information_schema or
-- run via Flyway/Liquibase on a fresh schema).
-- =======================================================================

-- 1. Users Table
-- Note: username and email already carry UNIQUE constraints, which create
-- backing B-tree indexes automatically — no duplicate indexes needed.

-- 2. JWT Tokens Table Indexes
-- Note: In MySQL 8.0 utf8mb4, VARCHAR(1000) exceeds the 3072-byte InnoDB
-- index key limit. For production token storage, store a SHA-256 hash
-- (CHAR(64)) instead of the raw JWT; token(255) prefix shown for legacy tables.
ALTER TABLE jwt_tokens MODIFY COLUMN token VARCHAR(1000) NOT NULL;
CREATE INDEX idx_jwt_tokens_token ON jwt_tokens(token(255));
CREATE INDEX idx_jwt_tokens_user_id ON jwt_tokens(user_id);
CREATE INDEX idx_jwt_tokens_expires_at ON jwt_tokens(expires_at);

-- 3. Cart Items Table Indexes
-- (user_id, product_id) covers single-column lookups on user_id via leftmost prefix.
CREATE UNIQUE INDEX uk_cart_user_product ON cart_items(user_id, product_id);

-- 4. Products Table Indexes
CREATE INDEX idx_products_category_id ON products(category_id);
CREATE INDEX idx_products_category_price ON products(category_id, price);
CREATE INDEX idx_products_category_rating ON products(category_id, average_rating);
CREATE INDEX idx_products_brand_price ON products(brand, price);
CREATE INDEX idx_products_price ON products(price);
CREATE INDEX idx_products_rating ON products(average_rating);
CREATE INDEX idx_products_name ON products(name);
CREATE INDEX idx_products_created_at ON products(created_at);

-- 5. Product Images Table Indexes
CREATE INDEX idx_product_images_product_id ON productimages(product_id);

-- 6. Orders Table Indexes (composite indexes avoid filesorts on history & analytics)
CREATE INDEX idx_orders_user_created ON orders(user_id, created_at);
CREATE INDEX idx_orders_status_created ON orders(status, created_at);
CREATE INDEX idx_orders_created_at ON orders(created_at);

-- 7. Order Items Table Indexes
CREATE INDEX idx_order_items_order_id ON order_items(order_id);
CREATE INDEX idx_order_items_product_id ON order_items(product_id);

-- 8. Order Status History Table Indexes
CREATE INDEX idx_order_status_history_order_ts ON order_status_history(order_id, timestamp);

-- 9. Reviews Table Indexes
-- Note: UNIQUE (user_id, product_id) already creates a backing index.
CREATE INDEX idx_reviews_product_created ON reviews(product_id, created_at);

-- 10. Addresses Table Indexes
CREATE INDEX idx_addresses_user_default_created ON addresses(user_id, is_default, created_at);

-- 11. Wishlist Items Table Indexes
CREATE INDEX idx_wishlist_user_created ON wishlist_items(user_id, created_at);

-- 12. Products Full-Text Search Index (optional follow-up)
-- Leading-wildcard LIKE '%term%' cannot use B-tree indexes. Enable FULLTEXT
-- and switch ProductRepository queries to MATCH...AGAINST after testing on MySQL 8.0:
-- CREATE FULLTEXT INDEX ft_products_search ON products(name, description, brand);
