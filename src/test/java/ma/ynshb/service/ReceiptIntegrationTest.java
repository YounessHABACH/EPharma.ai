package ma.ynshb.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import ma.ynshb.support.AbstractReceiptIntegrationTest;
import ma.ynshb.support.MutableClock;
import ma.ynshb.support.ReceiptBody;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Accepted receipts and conflicts of YH-001, through HTTP down to PostgreSQL. */
class ReceiptIntegrationTest extends AbstractReceiptIntegrationTest {

    @Test
    @DisplayName("ac-1-receive-new-medication-test")
    void receivesNewMedication() {
        // ARRANGE
        ReceiptBody receipt = ReceiptBody.valid().with("requiresPrescription", true);

        // ACT
        ApiResponse response = post(receipt);

        // ASSERT
        assertThat(response.status()).isEqualTo(201);
        assertCounts(1, 1, 1);
        Map<String, Object> medication = jdbc.queryForMap("SELECT * FROM medications");
        assertThat(medication)
                .containsEntry("name", "Doliprane")
                .containsEntry("dosage", "500 mg")
                .containsEntry("form", "tablet")
                .containsEntry("min_threshold", 10)
                .containsEntry("unit_price_cents", 1250L)
                .containsEntry("requires_prescription", true);
        Map<String, Object> batch = jdbc.queryForMap("SELECT * FROM batches");
        assertThat(batch)
                .containsEntry("medication_id", medication.get("id"))
                .containsEntry("batch_number", "L001")
                .containsEntry("quantity", 100);
        assertThat(jdbc.queryForObject("SELECT expiry_date FROM batches", LocalDate.class)).isEqualTo("2027-06-30");
    }

    @Test
    @DisplayName("ac-1-response-returns-medication-and-batch-test")
    void returnsMedicationAndBatch() {
        // ARRANGE
        ReceiptBody receipt = ReceiptBody.valid().with("requiresPrescription", true);

        // ACT
        ApiResponse response = post(receipt);

        // ASSERT
        var medication = response.body().path("medication");
        assertThat(medication.path("name").asString()).isEqualTo("Doliprane");
        assertThat(medication.path("dosage").asString()).isEqualTo("500 mg");
        assertThat(medication.path("form").asString()).isEqualTo("tablet");
        assertThat(medication.path("minThreshold").asInt()).isEqualTo(10);
        assertThat(medication.path("unitPrice").asInt()).isEqualTo(1250);
        assertThat(medication.path("requiresPrescription").asBoolean()).isTrue();
        var batch = response.body().path("batch");
        assertThat(batch.path("batchNumber").asString()).isEqualTo("L001");
        assertThat(batch.path("expiryDate").asString()).isEqualTo("2027-06-30");
        assertThat(batch.path("quantity").asInt()).isEqualTo(100);
    }

    @Test
    @DisplayName("ac-2-e9-receive-new-batch-of-known-medication-test")
    void receivesNewBatchOfKnownMedication() {
        // ARRANGE
        given(ReceiptBody.valid());

        // ACT
        ApiResponse response = post(ReceiptBody.valid()
                .with("batchNumber", "L002").with("quantity", 50).with("expiryDate", "2027-09-30"));

        // ASSERT
        assertThat(response.status()).isEqualTo(201);
        assertThat(quantityOfDoliprane("L002")).isEqualTo(50);
        assertThat(quantityOfDoliprane("L001")).isEqualTo(100);
        assertThat(jdbc.queryForObject("SELECT expiry_date FROM batches WHERE batch_number = 'L001'", LocalDate.class))
                .isEqualTo("2027-06-30");
        assertCounts(1, 2, 2);
    }

    @Test
    @DisplayName("ac-3-add-stock-to-existing-batch-test")
    void addsStockToExistingBatch() {
        // ARRANGE
        given(ReceiptBody.valid());

        // ACT
        ApiResponse response = post(ReceiptBody.valid().with("quantity", 40));

        // ASSERT
        assertThat(response.status()).isEqualTo(200);
        assertThat(response.body().path("batch").path("quantity").asInt()).isEqualTo(140);
        assertThat(quantityOfDoliprane("L001")).isEqualTo(140);
        assertCounts(1, 1, 2);
    }

    @Test
    @DisplayName("ac-3-e16-add-stock-to-empty-batch-test")
    void addsStockToEmptyBatch() {
        // ARRANGE
        given(ReceiptBody.valid());
        jdbc.update("UPDATE batches SET quantity = 0");

        // ACT
        ApiResponse response = post(ReceiptBody.valid().with("quantity", 40));

        // ASSERT
        assertThat(response.status()).isEqualTo(200);
        assertThat(quantityOfDoliprane("L001")).isEqualTo(40);
        assertCounts(1, 1, 2);
    }

    @Test
    @DisplayName("ac-5-e2-accept-batch-expiring-today-test")
    void acceptsBatchExpiringToday() {
        // ARRANGE
        ReceiptBody receipt = ReceiptBody.valid().with("expiryDate", "2026-12-14");

        // ACT
        ApiResponse newBatch = post(receipt);
        ApiResponse knownBatch = post(receipt);

        // ASSERT
        assertThat(newBatch.status()).isEqualTo(201);
        assertThat(knownBatch.status()).isEqualTo(200);
        assertThat(quantityOfDoliprane("L001")).isEqualTo(200);
    }

    @ParameterizedTest(name = "{displayName} [{0} in {1}: today is {2}]")
    @DisplayName("ac-4-ac-5-today-follows-pharmacy-time-zone-test")
    @CsvSource({
            "2026-12-13T23:30:00Z, Africa/Casablanca, 2026-12-14",
            "2026-12-14T00:30:00Z, America/New_York,  2026-12-13",
            "2026-12-14T23:59:59Z, UTC,               2026-12-14"
    })
    void followsPharmacyTimeZone(Instant now, ZoneId zone, LocalDate today) {
        // ARRANGE
        clock.set(now, zone);

        // ACT
        assertRejected(ReceiptBody.valid().with("expiryDate", today.minusDays(1).toString()), 400, "expiryDate");
        ApiResponse response = post(ReceiptBody.valid().with("expiryDate", today.toString()));

        // ASSERT
        assertThat(response.status()).isEqualTo(201);
    }

    @Test
    @DisplayName("ac-8-e10-same-batch-number-on-another-medication-test")
    void keepsSameBatchNumberOfAnotherMedicationSeparate() {
        // ARRANGE
        given(ReceiptBody.valid());

        // ACT
        ApiResponse response = post(ReceiptBody.valid()
                .with("name", "Amoxicilline").with("dosage", "1 g").with("quantity", 30)
                .with("expiryDate", "2028-01-31").with("requiresPrescription", true));

        // ASSERT
        assertThat(response.status()).isEqualTo(201);
        assertThat(quantityOf("Amoxicilline", "1 g", "tablet", "L001")).isEqualTo(30);
        assertThat(quantityOfDoliprane("L001")).isEqualTo(100);
        assertCounts(2, 2, 2);
    }

    @Test
    @DisplayName("ac-10-e12-match-ignoring-case-and-surrounding-spaces-test")
    void matchesIgnoringCaseAndSurroundingSpaces() {
        // ARRANGE
        given(ReceiptBody.valid());

        // ACT
        ApiResponse response = post(ReceiptBody.valid()
                .with("name", " doliprane ").with("dosage", "500 MG").with("form", "Tablet")
                .with("batchNumber", "l001").with("quantity", 10));

        // ASSERT
        assertThat(response.status()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT quantity FROM batches", Integer.class)).isEqualTo(110);
        assertCounts(1, 1, 2);
    }

    @ParameterizedTest(name = "{displayName} [{0}={1}]")
    @DisplayName("e12-each-identifying-field-ignores-case-and-spaces-test")
    @CsvSource({
            "name, '  Doliprane'", "name, DOLIPRANE",
            "dosage, '500 mg  '", "dosage, 500 Mg",
            "form, ' tablet '", "form, TABLET",
            "batchNumber, ' L001 '", "batchNumber, l001"
    })
    void matchesEachIdentifyingField(String field, String value) {
        // ARRANGE
        given(ReceiptBody.valid());

        // ACT
        ApiResponse response = post(ReceiptBody.valid().with(field, value).with("quantity", 10));

        // ASSERT
        assertThat(response.status()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT quantity FROM batches", Integer.class)).isEqualTo(110);
        assertCounts(1, 1, 2);
    }

    @Test
    @DisplayName("e12-first-receipt-with-spaces-matches-later-receipt-test")
    void matchesWhenTheFirstReceiptHadSpaces() {
        // ARRANGE
        given(ReceiptBody.valid().with("name", "  DOLIPRANE ").with("batchNumber", " l001 "));

        // ACT
        ApiResponse response = post(ReceiptBody.valid().with("quantity", 10));

        // ASSERT
        assertThat(response.status()).isEqualTo(200);
        assertCounts(1, 1, 2);
    }

    @Test
    @DisplayName("e12-accented-letters-ignore-case-test")
    void matchesAccentedLettersIgnoringCase() {
        // ARRANGE
        given(ReceiptBody.valid().with("name", "Éphédrine").with("form", "comprimé"));

        // ACT
        ApiResponse response = post(ReceiptBody.valid().with("name", "ÉPHÉDRINE").with("form", "COMPRIMÉ"));

        // ASSERT
        assertThat(response.status()).isEqualTo(200);
        assertCounts(1, 1, 2);
    }

    @ParameterizedTest(name = "{displayName} [{0}={1}]")
    @DisplayName("ac-10-e11-different-dosage-or-form-is-separate-medication-test")
    @CsvSource({"dosage, 1 g", "form, syrup"})
    void separatesMedicationsByDosageAndForm(String field, String value) {
        // ARRANGE
        given(ReceiptBody.valid());

        // ACT
        ApiResponse response = post(ReceiptBody.valid().with(field, value).with("quantity", 30));

        // ASSERT
        assertThat(response.status()).isEqualTo(201);
        assertThat(quantityOfDoliprane("L001")).isEqualTo(100);
        assertThat(jdbc.queryForObject(
                "SELECT b.quantity FROM batches b JOIN medications m ON m.id = b.medication_id WHERE m." + field
                        + " = ?", Integer.class, value)).isEqualTo(30);
        assertCounts(2, 2, 2);
    }

    @Test
    @DisplayName("ac-11-e13-reject-conflicting-expiry-date-test")
    void rejectsConflictingExpiryDate() {
        // ARRANGE
        given(ReceiptBody.valid());
        ReceiptBody receipt = ReceiptBody.valid()
                .with("expiryDate", "2027-09-30").with("unitPrice", 1300).with("minThreshold", 15);

        // ACT and ASSERT
        assertRejected(receipt, 409, "expiryDate");
    }

    @ParameterizedTest(name = "{displayName} [recorded={0}, batch={1}]")
    @DisplayName("ac-12-e14-reject-conflicting-prescription-flag-test")
    @CsvSource({"true, L001", "true, L002", "false, L001", "false, L002"})
    void rejectsConflictingPrescriptionFlag(boolean recorded, String batchNumber) {
        // ARRANGE
        given(ReceiptBody.valid().with("requiresPrescription", recorded));
        ReceiptBody receipt = ReceiptBody.valid().with("batchNumber", batchNumber)
                .with("requiresPrescription", !recorded).with("unitPrice", 1300).with("minThreshold", 15);

        // ACT and ASSERT
        assertRejected(receipt, 409, "requiresPrescription");
    }

    @Test
    @DisplayName("ac-11-ac-12-report-every-conflicting-field-test")
    void reportsEveryConflictingField() {
        // ARRANGE
        given(ReceiptBody.valid());
        ReceiptBody receipt = ReceiptBody.valid()
                .with("expiryDate", "2027-09-30").with("requiresPrescription", true);

        // ACT and ASSERT
        assertRejected(receipt, 409, "expiryDate", "requiresPrescription");
    }

    @ParameterizedTest(name = "{displayName} [batch={0}]")
    @DisplayName("ac-13-e15-update-price-and-threshold-test")
    @CsvSource({"L001, 200, 110", "L002, 201, 10"})
    void updatesPriceAndThreshold(String batchNumber, int status, int quantity) {
        // ARRANGE
        given(ReceiptBody.valid());

        // ACT
        ApiResponse response = post(ReceiptBody.valid().with("batchNumber", batchNumber).with("quantity", 10)
                .with("unitPrice", 1300).with("minThreshold", 15));

        // ASSERT
        assertThat(response.status()).isEqualTo(status);
        assertThat(response.body().path("medication").path("unitPrice").asInt()).isEqualTo(1300);
        assertThat(response.body().path("medication").path("minThreshold").asInt()).isEqualTo(15);
        assertThat(jdbc.queryForMap("SELECT * FROM medications"))
                .containsEntry("unit_price_cents", 1300L)
                .containsEntry("min_threshold", 15);
        assertThat(quantityOfDoliprane(batchNumber)).isEqualTo(quantity);
    }

    @Test
    @DisplayName("ac-14-record-one-movement-per-accepted-receipt-test")
    void recordsOneMovementPerAcceptedReceipt() {
        // ARRANGE
        Instant secondReceipt = Instant.parse("2026-12-14T23:45:00Z");
        ZoneId notUtc = ZoneId.of("Asia/Tokyo");

        // ACT
        given(ReceiptBody.valid());
        clock.set(secondReceipt, notUtc);
        given(ReceiptBody.valid().with("quantity", 40));

        // ASSERT
        Long batchId = jdbc.queryForObject("SELECT id FROM batches", Long.class);
        assertThat(jdbc.queryForList("SELECT batch_id, quantity, received_at FROM stock_movements ORDER BY id"))
                .containsExactly(
                        Map.of("batch_id", batchId, "quantity", 100,
                                "received_at", Timestamp.from(MutableClock.DEFAULT_INSTANT)),
                        Map.of("batch_id", batchId, "quantity", 40,
                                "received_at", Timestamp.from(secondReceipt)));
    }

    @Test
    @DisplayName("ac-14-failed-movement-records-nothing-test")
    void recordsNothingIfTheMovementCannotBeRecorded() {
        // ARRANGE
        given(ReceiptBody.valid());
        StockState before = stockState();
        jdbc.execute("ALTER TABLE stock_movements ADD CONSTRAINT test_refuse_7 CHECK (quantity <> 7)");

        // ACT
        ApiResponse knownBatch;
        ApiResponse newMedication;
        try {
            knownBatch = post(ReceiptBody.valid().with("quantity", 7).with("unitPrice", 1300));
            newMedication = post(ReceiptBody.valid().with("name", "Amoxicilline").with("quantity", 7));
        } finally {
            jdbc.execute("ALTER TABLE stock_movements DROP CONSTRAINT test_refuse_7");
        }

        // ASSERT
        assertThat(knownBatch.status()).isEqualTo(500);
        assertThat(newMedication.status()).isEqualTo(500);
        assertThat(knownBatch.body().toString()).doesNotContainIgnoringCase("test_refuse_7");
        assertThat(stockState()).isEqualTo(before);
    }

    @Test
    @DisplayName("ac-15-accept-threshold-of-zero-test")
    void acceptsThresholdOfZero() {
        // ARRANGE
        ReceiptBody receipt = ReceiptBody.valid().with("minThreshold", 0).with("unitPrice", 1).with("quantity", 1);

        // ACT
        ApiResponse response = post(receipt);

        // ASSERT
        assertThat(response.status()).isEqualTo(201);
        assertThat(jdbc.queryForMap("SELECT * FROM medications"))
                .containsEntry("min_threshold", 0)
                .containsEntry("unit_price_cents", 1L);
    }

    @ParameterizedTest(name = "{displayName} [quantity={0}]")
    @DisplayName("ac-16-e18-reject-quantity-above-storable-maximum-test")
    @ValueSource(ints = {1, Integer.MAX_VALUE})
    void rejectsQuantityAboveStorableMaximum(int quantity) {
        // ARRANGE
        given(ReceiptBody.valid().with("quantity", Integer.MAX_VALUE));

        // ACT and ASSERT
        assertRejected(ReceiptBody.valid().with("quantity", quantity), 400, "quantity");
    }

    @Test
    @DisplayName("e18-accept-quantity-reaching-exactly-the-maximum-test")
    void acceptsQuantityReachingExactlyTheMaximum() {
        // ARRANGE
        given(ReceiptBody.valid());
        int remaining = Integer.MAX_VALUE - 100;

        // ACT
        assertRejected(ReceiptBody.valid().with("quantity", remaining + 1), 400, "quantity");
        ApiResponse response = post(ReceiptBody.valid().with("quantity", remaining));

        // ASSERT
        assertThat(response.status()).isEqualTo(200);
        assertThat(quantityOfDoliprane("L001")).isEqualTo(Integer.MAX_VALUE);
    }

    @Test
    @DisplayName("e18-capacity-error-takes-precedence-over-conflict-test")
    void reportsCapacityBeforeConflict() {
        // ARRANGE
        given(ReceiptBody.valid().with("quantity", Integer.MAX_VALUE));
        ReceiptBody receipt = ReceiptBody.valid().with("quantity", 1)
                .with("expiryDate", "2027-09-30").with("requiresPrescription", true);

        // ACT and ASSERT
        assertRejected(receipt, 400, "quantity");
    }

    @Test
    @DisplayName("e19-same-receipt-twice-is-counted-twice-test")
    void countsTheSameReceiptTwice() {
        // ARRANGE
        ReceiptBody receipt = ReceiptBody.valid();

        // ACT
        ApiResponse first = post(receipt);
        ApiResponse second = post(receipt);

        // ASSERT
        assertThat(first.status()).isEqualTo(201);
        assertThat(second.status()).isEqualTo(200);
        assertThat(quantityOfDoliprane("L001")).isEqualTo(200);
        assertCounts(1, 1, 2);
    }
}
