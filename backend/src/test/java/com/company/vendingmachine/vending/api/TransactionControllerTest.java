package com.company.vendingmachine.vending.api;

import com.company.vendingmachine.product.domain.model.ProductId;
import com.company.vendingmachine.shared.application.idempotency.IdempotencyResult;
import com.company.vendingmachine.shared.application.idempotency.IdempotencyService;
import com.company.vendingmachine.shared.domain.model.Money;
import com.company.vendingmachine.vending.application.VendingMachineApplicationService;
import com.company.vendingmachine.vending.domain.model.Change;
import com.company.vendingmachine.vending.domain.model.Denomination;
import com.company.vendingmachine.vending.domain.model.MachineId;
import com.company.vendingmachine.vending.domain.model.MachineSerialNumber;
import com.company.vendingmachine.vending.domain.model.PurchaseResult;
import com.company.vendingmachine.vending.domain.model.RefundResult;
import com.company.vendingmachine.vending.domain.model.ReturnedMoney;
import com.company.vendingmachine.vending.domain.model.SlotCode;
import com.company.vendingmachine.vending.domain.model.TransactionId;
import com.company.vendingmachine.vending.domain.model.VendingDomainException;
import com.company.vendingmachine.vending.domain.model.VendingErrorCode;
import com.company.vendingmachine.vending.domain.model.VendingMachine;
import com.company.vendingmachine.vending.domain.model.VendingTransaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TransactionController.class)
class TransactionControllerTest {

    private static final String MACHINE = "VM-001";
    private static final TransactionId TRANSACTION_ID =
            TransactionId.of("18851e1f-843c-47fb-aebb-1c22499371dc");
    private static final ProductId PRODUCT_ID =
            ProductId.of("c01d9a21-7f03-44bd-a20a-7900ce10c244");
    private static final Instant STARTED_AT = Instant.parse("2026-08-19T12:00:00Z");
    private static final Instant COMPLETED_AT = Instant.parse("2026-08-19T12:01:00Z");
    private static final UUID IDEMPOTENCY_KEY =
            UUID.fromString("f27a664b-dbc6-4d5d-981e-82bd16d279bb");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private VendingMachineApplicationService service;

    @MockitoBean
    private IdempotencyService idempotencyService;

    @BeforeEach
    void executeIdempotentOperationImmediately() {
        doAnswer(invocation -> {
            @SuppressWarnings("unchecked")
            Supplier<Object> operation = invocation.getArgument(4, Supplier.class);
            return new IdempotencyResult<>(operation.get(), invocation.getArgument(2), false);
        }).when(idempotencyService).execute(any(), any(), anyInt(), any(), any());
    }

    @Test
    void startsTransaction() throws Exception {
        when(service.startTransaction(MACHINE)).thenReturn(activeTransaction());

        mockMvc.perform(post("/api/v1/machines/{machineId}/transactions", MACHINE))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(TRANSACTION_ID.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.balance.amount").value(0))
                .andExpect(jsonPath("$.balance.currency").value("UNIT"));
    }

    @Test
    void getsTransaction() throws Exception {
        when(service.getTransaction(MACHINE, TRANSACTION_ID)).thenReturn(activeTransaction());

        mockMvc.perform(get(
                        "/api/v1/machines/{machineId}/transactions/{transactionId}",
                        MACHINE,
                        TRANSACTION_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(TRANSACTION_ID.toString()));
    }

    @Test
    void insertsMoneyAndReturnsUpdatedTransaction() throws Exception {
        VendingMachine machine = machineContainingTransaction();
        machine.insertMoney(TRANSACTION_ID, Denomination.TWENTY, STARTED_AT.plusSeconds(1));
        when(service.getMachine(MACHINE)).thenReturn(machine);
        when(service.insertMoney(MACHINE, TRANSACTION_ID, 20)).thenReturn(Money.of(20));
        when(service.getTransaction(MACHINE, TRANSACTION_ID)).thenReturn(
                machine.currentTransaction().orElseThrow());

        mockMvc.perform(post(
                        "/api/v1/machines/{machineId}/transactions/{transactionId}/money",
                        MACHINE,
                        TRANSACTION_ID)
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"denomination\":20}"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Idempotency-Replayed", "false"))
                .andExpect(jsonPath("$.balance.amount").value(20))
                .andExpect(jsonPath("$.insertedMoney[0]").value(20));
    }

    @Test
    void selectsProductAndReturnsChangeBreakdown() throws Exception {
        PurchaseResult result = new PurchaseResult(
                TRANSACTION_ID,
                PRODUCT_ID,
                "Coke",
                SlotCode.of("A2"),
                Money.of(35),
                Change.of(Map.of(Denomination.FIVE, 1)),
                COMPLETED_AT);
        when(service.selectProduct(MACHINE, TRANSACTION_ID, SlotCode.of("A2"))).thenReturn(result);

        mockMvc.perform(post(
                        "/api/v1/machines/{machineId}/transactions/{transactionId}/selection",
                        MACHINE,
                        TRANSACTION_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slotCode\":\"A2\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productName").value("Coke"))
                .andExpect(jsonPath("$.unitPrice.amount").value(35))
                .andExpect(jsonPath("$.changeTotal.amount").value(5))
                .andExpect(jsonPath("$.change['5']").value(1));
    }

    @Test
    void refundsExactInsertedDenominations() throws Exception {
        RefundResult result = new RefundResult(
                TRANSACTION_ID,
                ReturnedMoney.of(List.of(Denomination.TWENTY, Denomination.TEN)),
                COMPLETED_AT);
        when(service.getMachine(MACHINE)).thenReturn(machineContainingTransaction());
        when(service.refund(MACHINE, TRANSACTION_ID)).thenReturn(result);

        mockMvc.perform(post(
                        "/api/v1/machines/{machineId}/transactions/{transactionId}/refund",
                        MACHINE,
                        TRANSACTION_ID)
                        .header("Idempotency-Key", IDEMPOTENCY_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total.amount").value(30))
                .andExpect(jsonPath("$.returnedDenominations[0]").value(20))
                .andExpect(jsonPath("$.returnedDenominations[1]").value(10));
    }

    @Test
    void rejectsInvalidRequestBodyWithProblemDetail() throws Exception {
        mockMvc.perform(post(
                        "/api/v1/machines/{machineId}/transactions/{transactionId}/money",
                        MACHINE,
                        TRANSACTION_ID)
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"denomination\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void monetaryOperationRequiresIdempotencyKey() throws Exception {
        mockMvc.perform(post(
                        "/api/v1/machines/{machineId}/transactions/{transactionId}/money",
                        MACHINE,
                        TRANSACTION_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"denomination\":20}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void mapsDomainConflictToProblemDetail() throws Exception {
        when(service.selectProduct(MACHINE, TRANSACTION_ID, SlotCode.of("A2")))
                .thenThrow(new VendingDomainException(
                        VendingErrorCode.INSUFFICIENT_BALANCE,
                        "Insufficient balance"));

        mockMvc.perform(post(
                        "/api/v1/machines/{machineId}/transactions/{transactionId}/selection",
                        MACHINE,
                        TRANSACTION_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slotCode\":\"A2\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_BALANCE"))
                .andExpect(jsonPath("$.detail").value("Insufficient balance"));
    }

    @Test
    void mapsOptimisticLockConflictToProblemDetail() throws Exception {
        when(service.selectProduct(MACHINE, TRANSACTION_ID, SlotCode.of("A2")))
                .thenThrow(new ObjectOptimisticLockingFailureException(VendingMachine.class, MACHINE));

        mockMvc.perform(post(
                        "/api/v1/machines/{machineId}/transactions/{transactionId}/selection",
                        MACHINE,
                        TRANSACTION_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slotCode\":\"A2\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONCURRENT_MODIFICATION"));
    }

    private VendingTransaction activeTransaction() {
        return machineContainingTransaction().currentTransaction().orElseThrow();
    }

    private VendingMachine machineContainingTransaction() {
        VendingMachine machine = VendingMachine.create(
                MachineId.generate(), MachineSerialNumber.of(MACHINE));
        machine.startTransaction(TRANSACTION_ID, STARTED_AT);
        return machine;
    }
}
