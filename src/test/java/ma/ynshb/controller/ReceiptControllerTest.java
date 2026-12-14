package ma.ynshb.controller;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import ma.ynshb.config.ClockConfig;
import ma.ynshb.dto.BatchResponse;
import ma.ynshb.dto.MedicationResponse;
import ma.ynshb.dto.ReceiptResponse;
import ma.ynshb.dto.ReceiptResult;
import ma.ynshb.exception.ExpiryDateConflictException;
import ma.ynshb.service.ReceiptService;
import ma.ynshb.support.FixedClockConfiguration;
import ma.ynshb.support.ReceiptBody;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** HTTP contract of {@link ReceiptController}, with a mocked service. */
@WebMvcTest(ReceiptController.class)
@Import({ClockConfig.class, FixedClockConfiguration.class})
class ReceiptControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ReceiptService service;

    @ParameterizedTest(name = "{displayName} [batch created={0}: {1}]")
    @DisplayName("ac-1-ac-3-status-tells-new-batch-from-added-stock-web-test")
    @CsvSource({"true, 201", "false, 200"})
    void returnsStatusAndResultingState(boolean batchCreated, int expectedStatus) throws Exception {
        // ARRANGE
        when(service.recordReceipt(any())).thenReturn(new ReceiptResult(batchCreated, new ReceiptResponse(
                new MedicationResponse(1L, "Doliprane", "500 mg", "tablet", 10, 1250, true),
                new BatchResponse(2L, "L001", LocalDate.of(2027, 6, 30), 140))));

        // ACT
        ResultActions response = send(ReceiptBody.valid().toJson());

        // ASSERT
        response.andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.medication.unitPrice").value(1250))
                .andExpect(jsonPath("$.medication.requiresPrescription").value(true))
                .andExpect(jsonPath("$.batch.expiryDate").value("2027-06-30"))
                .andExpect(jsonPath("$.batch.quantity").value(140));
    }

    @Test
    @DisplayName("ac-7-e7-invalid-fields-never-reach-the-service-web-test")
    void namesInvalidFieldsWithoutCallingTheService() throws Exception {
        // ARRANGE
        String json = ReceiptBody.valid().with("expiryDate", "2026-12-13").with("quantity", "ten").toJson();

        // ACT
        ResultActions response = send(json);

        // ASSERT
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("expiryDate", "quantity")));
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("ac-11-conflict-is-409-naming-the-field-web-test")
    void returnsConflictNamingTheField() throws Exception {
        // ARRANGE
        when(service.recordReceipt(any())).thenThrow(new ExpiryDateConflictException("other date"));

        // ACT
        ResultActions response = send(ReceiptBody.valid().toJson());

        // ASSERT
        response.andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("expiryDate")));
    }

    @Test
    @DisplayName("unexpected-failure-does-not-leak-details-web-test")
    void hidesUnexpectedFailureDetails() throws Exception {
        // ARRANGE
        when(service.recordReceipt(any())).thenThrow(new IllegalStateException("secret detail"));

        // ACT
        ResultActions response = send(ReceiptBody.valid().toJson());

        // ASSERT
        response.andExpect(status().isInternalServerError())
                .andExpect(content().string(not(containsString("secret detail"))));
    }

    private ResultActions send(String json) throws Exception {
        return mvc.perform(post("/api/v1/receipts").contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
