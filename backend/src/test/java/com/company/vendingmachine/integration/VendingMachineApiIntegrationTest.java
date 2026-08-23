package com.company.vendingmachine.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "outbox.publisher.enabled=false")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@Transactional
class VendingMachineApiIntegrationTest {

    private static final String MACHINE = "VM-001";

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("vending_machine")
                    .withUsername("vending")
                    .withPassword("vending");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private EntityManager entityManager;

    @Test
    void completesHappyPathPurchaseAndPersistsStockPurchaseAndOutboxAtomically() throws Exception {
        String transactionId = startTransaction();
        insertMoney(transactionId, 20, UUID.randomUUID());
        insertMoney(transactionId, 5, UUID.randomUUID());

        mockMvc.perform(post(transactionPath(transactionId) + "/selection")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slotCode\":\"A1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productName").value("Water"))
                .andExpect(jsonPath("$.unitPrice.amount").value(25))
                .andExpect(jsonPath("$.changeTotal.amount").value(0));

        entityManager.flush();
        assertThat(quantity("A1")).isEqualTo(9);
        assertThat(count("purchase")).isEqualTo(1);
        assertThat(count("outbox_event")).isGreaterThanOrEqualTo(5);
    }

    @Test
    void insufficientBalanceLeavesTransactionActiveAndStockUntouched() throws Exception {
        String transactionId = startTransaction();
        insertMoney(transactionId, 20, UUID.randomUUID());

        select(transactionId, "A1")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_BALANCE"));

        mockMvc.perform(get(transactionPath(transactionId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.balance.amount").value(20));
        assertThat(quantity("A1")).isEqualTo(10);
    }

    @Test
    void rejectsUnsupportedDenominationWithoutChangingBalance() throws Exception {
        String transactionId = startTransaction();

        insertMoneyRequest(transactionId, 25, UUID.randomUUID())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_DENOMINATION"));

        mockMvc.perform(get(transactionPath(transactionId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance.amount").value(0));
    }

    @Test
    void rejectsOutOfStockProductWithoutConsumingMoney() throws Exception {
        jdbcClient.sql("""
                UPDATE machine_slot SET quantity = 0
                WHERE machine_id = '20000000-0000-0000-0000-000000000001' AND slot_code = 'A1'
                """).update();
        String transactionId = startTransaction();
        insertMoney(transactionId, 20, UUID.randomUUID());
        insertMoney(transactionId, 5, UUID.randomUUID());

        select(transactionId, "A1")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PRODUCT_OUT_OF_STOCK"));

        mockMvc.perform(get(transactionPath(transactionId)))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.balance.amount").value(25));
        assertThat(quantity("A1")).isZero();
    }

    @Test
    void rejectsPurchaseWhenExactChangeCannotBeProducedWithoutMutatingState() throws Exception {
        jdbcClient.sql("""
                UPDATE cash_inventory SET quantity = 0
                WHERE machine_id = '20000000-0000-0000-0000-000000000001'
                """).update();
        String transactionId = startTransaction();
        insertMoney(transactionId, 50, UUID.randomUUID());

        select(transactionId, "A1")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CHANGE_NOT_AVAILABLE"));

        assertThat(quantity("A1")).isEqualTo(10);
        mockMvc.perform(get(transactionPath(transactionId)))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.balance.amount").value(50));
    }

    @Test
    void refundReturnsExactMoneyAndIdempotentRetryDoesNotRefundTwice() throws Exception {
        String transactionId = startTransaction();
        insertMoney(transactionId, 20, UUID.randomUUID());
        insertMoney(transactionId, 5, UUID.randomUUID());
        UUID refundKey = UUID.randomUUID();

        refund(transactionId, refundKey)
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotency-Replayed", "false"))
                .andExpect(jsonPath("$.total.amount").value(25))
                .andExpect(jsonPath("$.returnedDenominations").value(containsInAnyOrder(20, 5)));
        refund(transactionId, refundKey)
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotency-Replayed", "true"))
                .andExpect(jsonPath("$.total.amount").value(25));

        mockMvc.perform(get(transactionPath(transactionId)))
                .andExpect(jsonPath("$.status").value("REFUNDED"));
    }

    @Test
    void duplicateInsertMoneyRequestReturnsStoredResponseAndCreditsBalanceOnce() throws Exception {
        String transactionId = startTransaction();
        UUID idempotencyKey = UUID.randomUUID();

        insertMoneyRequest(transactionId, 20, idempotencyKey)
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotency-Replayed", "false"))
                .andExpect(jsonPath("$.balance.amount").value(20));
        insertMoneyRequest(transactionId, 20, idempotencyKey)
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotency-Replayed", "true"))
                .andExpect(jsonPath("$.balance.amount").value(20))
                .andExpect(jsonPath("$.insertedMoney.length()").value(1));
    }

    @Test
    void publishesExecutableOpenApiDocumentationWithTagsExamplesAndIdempotencyHeader() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Vending Machine API"))
                .andExpect(jsonPath("$.tags[?(@.name == 'Transactions')]").exists())
                .andExpect(jsonPath("$.paths['/api/v1/machines/{machineId}/transactions/{transactionId}/money']"
                        + ".post.parameters[?(@.name == 'Idempotency-Key')].required").value(true))
                .andExpect(jsonPath("$.components.schemas.InsertMoneyRequest.properties.denomination.example")
                        .value(20));
    }

    @Test
    void adminCanCreateAssignClearAndDeleteProductSlots() throws Exception {
        MvcResult createdProduct = mockMvc.perform(post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test Tonic\",\"price\":15}"))
                .andExpect(status().isCreated())
                .andReturn();
        String productId = objectMapper.readTree(createdProduct.getResponse().getContentAsString())
                .required("id").asText();

        mockMvc.perform(post("/api/v1/admin/machines/{machineId}/slots", MACHINE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"C1\",\"productId\":\"" + productId + "\",\"quantity\":3}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slots[?(@.code == 'C1')].productId").value(productId))
                .andExpect(jsonPath("$.slots[?(@.code == 'C1')].quantity").value(3));

        mockMvc.perform(get("/api/v1/machines/{machineId}/products", MACHINE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.slotCode == 'C1')].product.name").value("Test Tonic"));

        mockMvc.perform(put("/api/v1/admin/machines/{machineId}/slots/{slotCode}/product", MACHINE, "A1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":\"" + productId + "\",\"quantity\":4}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slots[?(@.code == 'A1')].productId").value(productId))
                .andExpect(jsonPath("$.slots[?(@.code == 'A1')].quantity").value(4));

        mockMvc.perform(delete("/api/v1/admin/machines/{machineId}/slots/{slotCode}/product", MACHINE, "A1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slots[?(@.code == 'A1')].productId").value(contains(nullValue())))
                .andExpect(jsonPath("$.slots[?(@.code == 'A1')].quantity").value(0));

        mockMvc.perform(delete("/api/v1/admin/machines/{machineId}/slots/{slotCode}", MACHINE, "C1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slots[?(@.code == 'C1')]").doesNotExist());
    }

    private String startTransaction() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/machines/{machineId}/transactions", MACHINE))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        return response.required("id").asText();
    }

    private void insertMoney(String transactionId, int denomination, UUID idempotencyKey) throws Exception {
        insertMoneyRequest(transactionId, denomination, idempotencyKey)
                .andExpect(status().isOk());
    }

    private org.springframework.test.web.servlet.ResultActions insertMoneyRequest(
            String transactionId,
            int denomination,
            UUID idempotencyKey) throws Exception {
        return mockMvc.perform(post(transactionPath(transactionId) + "/money")
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"denomination\":" + denomination + "}"));
    }

    private org.springframework.test.web.servlet.ResultActions select(String transactionId, String slotCode)
            throws Exception {
        return mockMvc.perform(post(transactionPath(transactionId) + "/selection")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"slotCode\":\"" + slotCode + "\"}"));
    }

    private org.springframework.test.web.servlet.ResultActions refund(String transactionId, UUID idempotencyKey)
            throws Exception {
        return mockMvc.perform(post(transactionPath(transactionId) + "/refund")
                .header("Idempotency-Key", idempotencyKey));
    }

    private String transactionPath(String transactionId) {
        return "/api/v1/machines/" + MACHINE + "/transactions/" + transactionId;
    }

    private int quantity(String slotCode) {
        return jdbcClient.sql("""
                SELECT quantity FROM machine_slot
                WHERE machine_id = '20000000-0000-0000-0000-000000000001' AND slot_code = :slotCode
                """).param("slotCode", slotCode).query(Integer.class).single();
    }

    private int count(String table) {
        return jdbcClient.sql("SELECT COUNT(*) FROM " + table).query(Integer.class).single();
    }
}
