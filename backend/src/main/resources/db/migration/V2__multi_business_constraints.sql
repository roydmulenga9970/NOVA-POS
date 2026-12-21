-- V2: multi-business constraint tightening
--
-- Applied after Phase E.5.x code is deployed. V1 left business_id nullable
-- with no FK so old code kept working; V2 closes those gaps now that every
-- service sets and filters by business_id.
--
-- Flyway wraps this file in a transaction automatically. Do NOT add BEGIN/COMMIT.

-- 1. business_id NOT NULL -----------------------------------------------------
ALTER TABLE products            ALTER COLUMN business_id SET NOT NULL;
ALTER TABLE sales               ALTER COLUMN business_id SET NOT NULL;
ALTER TABLE sale_items          ALTER COLUMN business_id SET NOT NULL;
ALTER TABLE inventory_movements ALTER COLUMN business_id SET NOT NULL;

-- 2. FK to businesses (V1 added columns but no FK) ----------------------------
ALTER TABLE products
    ADD CONSTRAINT fk_products_business
    FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE RESTRICT;

ALTER TABLE sales
    ADD CONSTRAINT fk_sales_business
    FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE RESTRICT;

ALTER TABLE sale_items
    ADD CONSTRAINT fk_sale_items_business
    FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE RESTRICT;

ALTER TABLE inventory_movements
    ADD CONSTRAINT fk_inventory_movements_business
    FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE RESTRICT;

-- 3. Composite unique targets for the composite FKs in step 4 ----------------
ALTER TABLE products ADD CONSTRAINT uq_products_business_id_id UNIQUE (business_id, id);
ALTER TABLE sales    ADD CONSTRAINT uq_sales_business_id_id    UNIQUE (business_id, id);

-- 4. Composite FKs — DB-level tenant consistency ------------------------------
-- A sale_item cannot reference a sale or product from another business.
-- An inventory_movement cannot reference a product from another business.
ALTER TABLE sale_items DROP CONSTRAINT fk_sale_items_sale;
ALTER TABLE sale_items ADD CONSTRAINT fk_sale_items_sale_business
    FOREIGN KEY (business_id, sale_id) REFERENCES sales (business_id, id)
    ON DELETE RESTRICT;

ALTER TABLE sale_items DROP CONSTRAINT fk_sale_items_product;
ALTER TABLE sale_items ADD CONSTRAINT fk_sale_items_product_business
    FOREIGN KEY (business_id, product_id) REFERENCES products (business_id, id)
    ON DELETE RESTRICT;

ALTER TABLE inventory_movements DROP CONSTRAINT fk_inventory_movements_product;
ALTER TABLE inventory_movements ADD CONSTRAINT fk_inventory_movements_product_business
    FOREIGN KEY (business_id, product_id) REFERENCES products (business_id, id)
    ON DELETE RESTRICT;

-- 5. Barcode uniqueness: business-scoped ---------------------------------------
-- Same index name so ProductService.saveWithBarcodeConflictHandling catch
-- block still matches. Two businesses can now share a barcode.
DROP INDEX IF EXISTS ux_products_barcode;
CREATE UNIQUE INDEX ux_products_barcode ON products (business_id, barcode);

-- 6. Retire the global employee constraints -----------------------------------
-- business_employees already has the business-scoped replacements from V1:
--   ux_business_employees_single_active_admin
--   ux_business_employees_login_name_lower
-- Dropping these global indexes allows the same employee name to exist
-- across businesses (they are scoped by business via business_employees)
-- and allows multiple ADMIN employees across businesses.
DROP INDEX IF EXISTS ux_employees_single_admin;
DROP INDEX IF EXISTS ux_employees_name_lower;

-- 7. Business-scoped query performance indexes --------------------------------
CREATE INDEX idx_products_business         ON products (business_id);
CREATE INDEX idx_sales_business_created_at ON sales (business_id, created_at DESC, id DESC);
