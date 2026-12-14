package ma.ynshb.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import ma.ynshb.support.AbstractReceiptIntegrationTest;
import ma.ynshb.support.ReceiptBody;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Invalid receipts of YH-001: each one is refused with every field at fault, and changes no row. */
class ReceiptValidationIntegrationTest extends AbstractReceiptIntegrationTest {

    private static final String[] ALL_FIELDS = {"name", "dosage", "form", "batchNumber", "expiryDate", "quantity",
            "minThreshold", "unitPrice", "requiresPrescription"};

    @ParameterizedTest(name = "{displayName} [{0}]")
    @DisplayName("ac-4-e1-reject-expired-batch-test")
    @ValueSource(strings = {"2026-12-13", "2025-12-14", "1999-01-01"})
    void rejectsExpiredBatch(String expiryDate) {
        // ARRANGE
        ReceiptBody receipt = ReceiptBody.valid().with("expiryDate", expiryDate);

        // ACT and ASSERT
        assertInvalidInAnyStockState(receipt, "expiryDate");
    }

    @Test
    @DisplayName("ac-4-e1-reject-known-batch-once-expired-test")
    void rejectsKnownBatchOnceExpired() {
        // ARRANGE
        given(ReceiptBody.valid().with("expiryDate", "2026-12-14"));
        clock.set(Instant.parse("2026-12-15T08:00:00Z"), ZoneOffset.UTC);

        // ACT and ASSERT
        assertRejected(ReceiptBody.valid().with("expiryDate", "2026-12-14"), 400, "expiryDate");
    }

    @ParameterizedTest(name = "{displayName} [{0}]")
    @DisplayName("ac-6-e3-reject-non-positive-quantity-test")
    @ValueSource(ints = {0, -1, -5, Integer.MIN_VALUE})
    void rejectsNonPositiveQuantity(int quantity) {
        // ARRANGE
        ReceiptBody receipt = ReceiptBody.valid().with("quantity", quantity);

        // ACT and ASSERT
        assertInvalidInAnyStockState(receipt, "quantity");
        assertThat(quantityOfDoliprane("L001")).isEqualTo(100);
    }

    static Stream<Arguments> missingFields() {
        return Stream.of(ALL_FIELDS).flatMap(field -> Stream.of(
                arguments(field, "absent", ReceiptBody.valid().without(field)),
                arguments(field, "null", ReceiptBody.valid().with(field, null))));
    }

    @ParameterizedTest(name = "{displayName} [{0} {1}]")
    @DisplayName("ac-7-e5-reject-missing-field-test")
    @MethodSource("missingFields")
    void rejectsMissingField(String field, String how, ReceiptBody receipt) {
        // ARRANGE: the receipt is an argument

        // ACT and ASSERT
        assertInvalidInAnyStockState(receipt, field);
    }

    static Stream<Arguments> blankFields() {
        return Stream.of("name", "dosage", "form", "batchNumber")
                .flatMap(field -> Stream.of("", "   ", "\t\n").map(blank -> arguments(field, blank)));
    }

    @ParameterizedTest(name = "{displayName} [{0} #{index}]")
    @DisplayName("ac-7-e5-reject-blank-text-test")
    @MethodSource("blankFields")
    void rejectsBlankText(String field, String blank) {
        // ARRANGE
        ReceiptBody receipt = ReceiptBody.valid().with(field, blank);

        // ACT and ASSERT
        assertInvalidInAnyStockState(receipt, field);
    }

    static Stream<Arguments> malformedValues() {
        return Stream.of(
                // E4: not a whole number, or not a number
                arguments("quantity", new BigDecimal("10.5")),
                arguments("quantity", new BigDecimal("0.5")),
                arguments("quantity", "ten"),
                arguments("quantity", true),
                arguments("quantity", List.of(10)),
                arguments("minThreshold", new BigDecimal("1.5")),
                arguments("minThreshold", "low"),
                // unit price is an integer number of cents
                arguments("unitPrice", new BigDecimal("12.50")),
                arguments("unitPrice", "12,50"),
                arguments("unitPrice", Map.of("amount", 1250)),
                // E6: malformed or impossible date
                arguments("expiryDate", "2027-02-30"),
                arguments("expiryDate", "2027-02-29"),
                arguments("expiryDate", "2027-13-01"),
                arguments("expiryDate", "2027-00-10"),
                arguments("expiryDate", "30/06/2027"),
                arguments("expiryDate", "2027-6-30"),
                arguments("expiryDate", "20270630"),
                arguments("expiryDate", "2027-06-30T00:00:00"),
                arguments("expiryDate", "+12027-06-30"),
                arguments("expiryDate", "tomorrow"),
                arguments("expiryDate", ""),
                arguments("expiryDate", 20270630),
                arguments("expiryDate", List.of(2027, 6, 30)),
                // other types
                arguments("requiresPrescription", "yes"),
                arguments("requiresPrescription", 1),
                arguments("name", 123),
                arguments("dosage", List.of("500 mg")),
                arguments("form", false),
                arguments("batchNumber", Map.of("id", "L001")));
    }

    @ParameterizedTest(name = "{displayName} [{0}={1}]")
    @DisplayName("ac-7-e4-e6-reject-malformed-value-test")
    @MethodSource("malformedValues")
    void rejectsMalformedValue(String field, Object value) {
        // ARRANGE
        ReceiptBody receipt = ReceiptBody.valid().with(field, value);

        // ACT and ASSERT
        assertInvalidInAnyStockState(receipt, field);
    }

    @Test
    @DisplayName("e6-accept-leap-day-test")
    void acceptsLeapDay() {
        // ARRANGE
        ReceiptBody receipt = ReceiptBody.valid().with("expiryDate", "2028-02-29");

        // ACT
        ApiResponse response = post(receipt);

        // ASSERT
        assertThat(response.status()).isEqualTo(201);
    }

    @Test
    @DisplayName("ac-7-e7-report-every-missing-field-test")
    void reportsEveryMissingField() {
        // ARRANGE
        ReceiptBody receipt = ReceiptBody.valid();
        for (String field : ALL_FIELDS) {
            receipt = receipt.without(field);
        }

        // ACT and ASSERT
        assertInvalidInAnyStockState(receipt, ALL_FIELDS);
    }

    @Test
    @DisplayName("ac-7-e7-report-every-invalid-field-of-mixed-kinds-test")
    void reportsEveryInvalidFieldOfMixedKinds() {
        // ARRANGE
        ReceiptBody receipt = ReceiptBody.valid()
                .with("name", "  ")
                .with("dosage", 500)
                .without("form")
                .with("batchNumber", null)
                .with("expiryDate", "2027-02-30")
                .with("quantity", new BigDecimal("1.5"))
                .with("minThreshold", -1)
                .with("unitPrice", 0)
                .with("requiresPrescription", "maybe");

        // ACT and ASSERT
        assertInvalidInAnyStockState(receipt, ALL_FIELDS);
    }

    @Test
    @DisplayName("ac-7-e7-report-expired-date-with-other-errors-test")
    void reportsExpiredDateTogetherWithOtherErrors() {
        // ARRANGE
        ReceiptBody receipt = ReceiptBody.valid().with("expiryDate", "2026-12-13").with("quantity", -5);

        // ACT and ASSERT
        assertInvalidInAnyStockState(receipt, "expiryDate", "quantity");
    }

    static Stream<Arguments> invalidPricesAndThresholds() {
        return Stream.of(
                arguments("unitPrice", 0), arguments("unitPrice", -1), arguments("unitPrice", -1250),
                arguments("minThreshold", -1), arguments("minThreshold", Integer.MIN_VALUE));
    }

    @ParameterizedTest(name = "{displayName} [{0}={1}]")
    @DisplayName("ac-15-e8-reject-invalid-price-or-threshold-test")
    @MethodSource("invalidPricesAndThresholds")
    void rejectsInvalidPriceOrThreshold(String field, int value) {
        // ARRANGE
        ReceiptBody receipt = ReceiptBody.valid().with(field, value);

        // ACT and ASSERT
        assertInvalidInAnyStockState(receipt, field);
    }

    @ParameterizedTest(name = "{displayName} [{0}]")
    @DisplayName("e18-reject-single-quantity-above-maximum-test")
    @ValueSource(strings = {"2147483648", "4294967297", "9223372036854775808", "100000000000000000000"})
    void rejectsSingleQuantityAboveMaximum(String quantity) {
        // ARRANGE
        ReceiptBody receipt = ReceiptBody.valid().with("quantity", new BigInteger(quantity));

        // ACT and ASSERT
        assertInvalidInAnyStockState(receipt, "quantity");
    }

    @Test
    @DisplayName("invalid-and-conflicting-receipt-is-bad-request-test")
    void reportsInvalidFieldsBeforeConflicts() {
        // ARRANGE
        given(ReceiptBody.valid());
        ReceiptBody receipt = ReceiptBody.valid()
                .with("quantity", 0).with("expiryDate", "2027-09-30").with("requiresPrescription", true);

        // ACT and ASSERT
        assertRejected(receipt, 400, "quantity");
    }

    @ParameterizedTest(name = "{displayName} [#{index}]")
    @DisplayName("unreadable-body-records-nothing-test")
    @ValueSource(strings = {"", "{", "[]", "null", "\"text\""})
    void rejectsUnreadableBody(String json) {
        // ARRANGE
        given(ReceiptBody.valid());
        StockState before = stockState();

        // ACT
        ApiResponse response = post(json);

        // ASSERT
        assertThat(response.status()).isEqualTo(400);
        assertThat(stockState()).isEqualTo(before);
    }
}
