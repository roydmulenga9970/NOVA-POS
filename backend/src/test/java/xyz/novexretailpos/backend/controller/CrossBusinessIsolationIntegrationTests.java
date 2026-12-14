package xyz.novexretailpos.backend.controller;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Cross-business integration tests (Phase E.5.9).
 *
 * Proves that business A and business B cannot see or touch each other's
 * data across every authenticated endpoint: products, sales, analytics,
 * inventory, employees, and business listing.
 *
 * Uses the dedicated novex_pos_test database (see src/test/resources/
 * application.properties). Fixtures are scoped by name prefix and cleaned
 * before/after every test, so this class coexists with
 * OwnerActivationIntegrationTests without interference.
 *
 * The 3 positive controls (ownerA_getProductsOwnBusiness_200,
 * cashierA_login_getProductsSeesOwnBusinessOnly, cashierA_createSale_201)
 * exist so that a 404 on a negative test cannot be a false pass.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CrossBusinessIsolationIntegrationTests {

    private static final String OWNER_A_EMAIL = "e59-test-owner-a@test.local";
    private static final String OWNER_B_EMAIL = "e59-test-owner-b@test.local";
    private static final String OWNER_PASSWORD = "TestPassword!2026";

    private static final String CASHIER_PIN = "445566";

    private static final String BUSINESS_A_NAME = "E5.9 TEST Business A";
    private static final String BUSINESS_B_NAME = "E5.9 TEST Business B";

    private static final String CASHIER_A_NAME = "E5.9 Test Cashier A";
    private static final String CASHIER_B_NAME = "E5.9 Test Cashier B";

    private static final String PRODUCT_A_NAME = "E5.9 Test Product A";
    private static final String PRODUCT_B_NAME = "E5.9 Test Product B";
    private static final String PRODUCT_A_BARCODE = "E59TESTA0001";
    private static final String PRODUCT_B_BARCODE = "E59TESTB0001";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private Long businessAId;
    private Long businessBId;
    private Long productAId;
    private Long productBId;

    @BeforeEach
    void setUp() {
        cleanupFixtures();
        seedFixtures();
    }

    @AfterEach
    void tearDown() {
        cleanupFixtures();
    }

    // ---------------------------------------------------------------
    // Test 1: ownerA sees only their own business in /api/businesses
    // ---------------------------------------------------------------
    @Test
    void ownerA_loginSeesOnlyOwnBusiness() throws Exception {
        String token = loginOwner(OWNER_A_EMAIL, OWNER_PASSWORD);

        mockMvc.perform(get("/api/businesses")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", hasItem(BUSINESS_A_NAME)))
                .andExpect(jsonPath("$[*].name", not(hasItem(BUSINESS_B_NAME))));
    }

    // ---------------------------------------------------------------
    // Test 2: ownerB symmetric (mirror of test 1)
    // ---------------------------------------------------------------
    @Test
    void ownerB_loginSeesOnlyOwnBusiness() throws Exception {
        String token = loginOwner(OWNER_B_EMAIL, OWNER_PASSWORD);

        mockMvc.perform(get("/api/businesses")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", hasItem(BUSINESS_B_NAME)))
                .andExpect(jsonPath("$[*].name", not(hasItem(BUSINESS_A_NAME))));
    }

    // ---------------------------------------------------------------
    // Test 3: positive control — ownerA reads own products (200)
    // ---------------------------------------------------------------
    @Test
    void ownerA_getProductsOwnBusiness_200() throws Exception {
        String token = loginOwner(OWNER_A_EMAIL, OWNER_PASSWORD);

        mockMvc.perform(get("/api/products")
                .header("Authorization", "Bearer " + token)
                .header("X-Business-Id", businessAId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", hasItem(PRODUCT_A_NAME)))
                .andExpect(jsonPath("$[*].name", not(hasItem(PRODUCT_B_NAME))));
    }

    // ---------------------------------------------------------------
    // Test 4: ownerA reads products with B's X-Business-Id → 404
    // ---------------------------------------------------------------
    @Test
    void ownerA_getProductsOtherBusiness_404() throws Exception {
        String token = loginOwner(OWNER_A_EMAIL, OWNER_PASSWORD);

        mockMvc.perform(get("/api/products")
                .header("Authorization", "Bearer " + token)
                .header("X-Business-Id", businessBId))
                .andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------------
    // Test 5: ownerA reads sales with B's X-Business-Id → 404
    // ---------------------------------------------------------------
    @Test
    void ownerA_getSalesOtherBusiness_404() throws Exception {
        String token = loginOwner(OWNER_A_EMAIL, OWNER_PASSWORD);

        mockMvc.perform(get("/api/sales")
                .header("Authorization", "Bearer " + token)
                .header("X-Business-Id", businessBId))
                .andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------------
    // Test 6: ownerA reads analytics with B's X-Business-Id → 404
    // ---------------------------------------------------------------
    @Test
    void ownerA_getAnalyticsOtherBusiness_404() throws Exception {
        String token = loginOwner(OWNER_A_EMAIL, OWNER_PASSWORD);

        mockMvc.perform(get("/api/analytics/overview")
                .param("from", "2024-01-01")
                .param("to", "2024-01-02")
                .header("Authorization", "Bearer " + token)
                .header("X-Business-Id", businessBId))
                .andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------------
    // Test 7: ownerA reads inventory with B's X-Business-Id → 404
    // ---------------------------------------------------------------
    @Test
    void ownerA_getInventoryOtherBusiness_404() throws Exception {
        String token = loginOwner(OWNER_A_EMAIL, OWNER_PASSWORD);

        mockMvc.perform(get("/api/inventory/low-stock")
                .header("Authorization", "Bearer " + token)
                .header("X-Business-Id", businessBId))
                .andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------------
    // Test 8: ownerA reads employees with B's X-Business-Id → 404
    // ---------------------------------------------------------------
    @Test
    void ownerA_getEmployeesOtherBusiness_404() throws Exception {
        String token = loginOwner(OWNER_A_EMAIL, OWNER_PASSWORD);

        mockMvc.perform(get("/api/employees")
                .header("Authorization", "Bearer " + token)
                .header("X-Business-Id", businessBId))
                .andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------------
    // Test 9: ownerA creates product in B's business → 404
    // ---------------------------------------------------------------
    @Test
    void ownerA_createProductOtherBusiness_404() throws Exception {
        String token = loginOwner(OWNER_A_EMAIL, OWNER_PASSWORD);

        mockMvc.perform(post("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "name": "Unauthorized Product",
                            "price": 9.99,
                            "quantity": 1,
                            "barcode": "E59UNAUTH01"
                        }
                        """)
                .header("Authorization", "Bearer " + token)
                .header("X-Business-Id", businessBId))
                .andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------------
    // Test 10: positive control — cashierA reads own products (200)
    // ---------------------------------------------------------------
    @Test
    void cashierA_login_getProductsSeesOwnBusinessOnly() throws Exception {
        String token = loginCashier(businessAId, CASHIER_A_NAME, CASHIER_PIN);

        mockMvc.perform(get("/api/products")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", hasItem(PRODUCT_A_NAME)))
                .andExpect(jsonPath("$[*].name", not(hasItem(PRODUCT_B_NAME))));
    }

    // ---------------------------------------------------------------
    // Test 11: cashierA JWT (business A) + X-Business-Id (business B) → 404
    // ---------------------------------------------------------------
    @Test
    void cashierA_withMismatchedBusinessHeader_404() throws Exception {
        String token = loginCashier(businessAId, CASHIER_A_NAME, CASHIER_PIN);

        mockMvc.perform(get("/api/products")
                .header("Authorization", "Bearer " + token)
                .header("X-Business-Id", businessBId))
                .andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------------
    // Test 12: positive control — cashierA creates a sale (201)
    // ---------------------------------------------------------------
    @Test
    void cashierA_createSale_201() throws Exception {
        String token = loginCashier(businessAId, CASHIER_A_NAME, CASHIER_PIN);

        mockMvc.perform(post("/api/sales")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"items": [{"productId": %d, "quantity": 1}]}
                        """.formatted(productAId))
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());
    }

    // ---------------------------------------------------------------
    // Test 13: cashierA tries to void a sale → 403
    // ---------------------------------------------------------------
    @Test
    void cashierA_voidSale_403() throws Exception {
        String token = loginCashier(businessAId, CASHIER_A_NAME, CASHIER_PIN);

        mockMvc.perform(post("/api/sales/999999/void")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------------
    // Test 14: cashierA tries to list employees → 403
    // ---------------------------------------------------------------
    @Test
    void cashierA_getEmployees_403() throws Exception {
        String token = loginCashier(businessAId, CASHIER_A_NAME, CASHIER_PIN);

        mockMvc.perform(get("/api/employees")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------

    private String loginOwner(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/owner-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    private String loginCashier(Long businessId, String name, String pin) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/cashier-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"businessId": %d, "name": "%s", "pin": "%s"}
                                """.formatted(businessId, name, pin)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    private void cleanupFixtures() {
        // FK order: sale_items -> sales -> inventory_movements -> products
        // -> business_employees -> businesses -> employees -> owners
        jdbc.update("""
                DELETE FROM sale_items WHERE sale_id IN (
                    SELECT id FROM sales WHERE business_id IN (
                        SELECT id FROM businesses WHERE name LIKE 'E5.9 TEST Business%'
                    )
                )
                """);
        jdbc.update("""
                DELETE FROM sales WHERE business_id IN (
                    SELECT id FROM businesses WHERE name LIKE 'E5.9 TEST Business%'
                )
                """);
        jdbc.update("""
                DELETE FROM inventory_movements WHERE business_id IN (
                    SELECT id FROM businesses WHERE name LIKE 'E5.9 TEST Business%'
                )
                """);
        jdbc.update("""
                DELETE FROM products WHERE business_id IN (
                    SELECT id FROM businesses WHERE name LIKE 'E5.9 TEST Business%'
                )
                """);
        jdbc.update("""
                DELETE FROM business_employees
                WHERE business_id IN (
                    SELECT id FROM businesses WHERE name LIKE 'E5.9 TEST Business%'
                )
                OR employee_id IN (
                    SELECT id FROM employees WHERE name LIKE 'E5.9 Test%'
                )
                """);
        jdbc.update("""
                DELETE FROM businesses WHERE name LIKE 'E5.9 TEST Business%'
                """);
        jdbc.update("""
                DELETE FROM employees WHERE name LIKE 'E5.9 Test%'
                """);
        jdbc.update("""
                DELETE FROM owners WHERE email LIKE 'e59-test-%@test.local'
                """);
    }

    private void seedFixtures() {
        String ownerHash = passwordEncoder.encode(OWNER_PASSWORD);
        String cashierHash = passwordEncoder.encode(CASHIER_PIN);

        Long ownerAId = jdbc.queryForObject("""
                INSERT INTO owners (email, password_hash, name, active, token_version,
                                    activated_at, created_at, updated_at)
                VALUES (?, ?, 'E5.9 Test Owner A', TRUE, 0, NOW(), NOW(), NOW())
                RETURNING id
                """, Long.class, OWNER_A_EMAIL, ownerHash);

        Long ownerBId = jdbc.queryForObject("""
                INSERT INTO owners (email, password_hash, name, active, token_version,
                                    activated_at, created_at, updated_at)
                VALUES (?, ?, 'E5.9 Test Owner B', TRUE, 0, NOW(), NOW(), NOW())
                RETURNING id
                """, Long.class, OWNER_B_EMAIL, ownerHash);

        businessAId = jdbc.queryForObject("""
                INSERT INTO businesses (name, owner_id, active, created_at, updated_at)
                VALUES (?, ?, TRUE, NOW(), NOW())
                RETURNING id
                """, Long.class, BUSINESS_A_NAME, ownerAId);

        businessBId = jdbc.queryForObject("""
                INSERT INTO businesses (name, owner_id, active, created_at, updated_at)
                VALUES (?, ?, TRUE, NOW(), NOW())
                RETURNING id
                """, Long.class, BUSINESS_B_NAME, ownerBId);

        Long cashierAId = jdbc.queryForObject("""
                INSERT INTO employees (name, role, pin_hash, active, failed_login_attempts,
                                       token_version, created_at, updated_at)
                VALUES (?, 'CASHIER', ?, TRUE, 0, 0, NOW(), NOW())
                RETURNING id
                """, Long.class, CASHIER_A_NAME, cashierHash);

        Long cashierBId = jdbc.queryForObject("""
                INSERT INTO employees (name, role, pin_hash, active, failed_login_attempts,
                                       token_version, created_at, updated_at)
                VALUES (?, 'CASHIER', ?, TRUE, 0, 0, NOW(), NOW())
                RETURNING id
                """, Long.class, CASHIER_B_NAME, cashierHash);

        jdbc.update("""
                INSERT INTO business_employees (business_id, employee_id, login_name, role, active, created_at)
                VALUES (?, ?, ?, 'CASHIER', TRUE, NOW())
                """, businessAId, cashierAId, CASHIER_A_NAME);

        jdbc.update("""
                INSERT INTO business_employees (business_id, employee_id, login_name, role, active, created_at)
                VALUES (?, ?, ?, 'CASHIER', TRUE, NOW())
                """, businessBId, cashierBId, CASHIER_B_NAME);

        productAId = jdbc.queryForObject("""
                INSERT INTO products (name, price, quantity, barcode, low_stock_threshold, business_id)
                VALUES (?, 10.00, 10, ?, 1, ?)
                RETURNING id
                """, Long.class, PRODUCT_A_NAME, PRODUCT_A_BARCODE, businessAId);

        productBId = jdbc.queryForObject("""
                INSERT INTO products (name, price, quantity, barcode, low_stock_threshold, business_id)
                VALUES (?, 20.00, 10, ?, 1, ?)
                RETURNING id
                """, Long.class, PRODUCT_B_NAME, PRODUCT_B_BARCODE, businessBId);
    }
}
