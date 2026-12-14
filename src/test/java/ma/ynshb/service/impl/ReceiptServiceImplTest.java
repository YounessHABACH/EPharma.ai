package ma.ynshb.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import ma.ynshb.dto.FieldErrorDetail;
import ma.ynshb.dto.ReceiptRequest;
import ma.ynshb.dto.ReceiptResult;
import ma.ynshb.entity.Batch;
import ma.ynshb.entity.Medication;
import ma.ynshb.entity.StockMovement;
import ma.ynshb.exception.BusinessException;
import ma.ynshb.exception.DataConflictException;
import ma.ynshb.exception.InvalidDataException;
import ma.ynshb.mapper.ReceiptMapper;
import ma.ynshb.repository.BatchRepository;
import ma.ynshb.repository.MedicationRepository;
import ma.ynshb.repository.StockMovementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;

/** Business rules of {@link ReceiptServiceImpl}, with mocked repositories and the real mapper. */
class ReceiptServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-12-14T10:15:30Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 14);
    private static final LocalDate EXPIRY = LocalDate.of(2027, 6, 30);

    private final MedicationRepository medications = mock();
    private final BatchRepository batches = mock();
    private final StockMovementRepository movements = mock();
    private final ReceiptServiceImpl service = new ReceiptServiceImpl(medications, batches, movements,
            Mappers.getMapper(ReceiptMapper.class), Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void returnSavedBatches() {
        when(batches.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    @DisplayName("ac-1-create-unknown-medication-and-batch-unit-test")
    void createsUnknownMedicationAndBatch() {
        // ARRANGE
        when(medications.findByNameAndDosageAndFormForUpdate("Doliprane", "500 mg", "tablet"))
                .thenReturn(Optional.empty(), Optional.of(medication(false)));
        when(batches.findByBatchNumberForUpdate(any(), any())).thenReturn(Optional.empty());

        // ACT
        ReceiptResult result = service.recordReceipt(receipt(100, EXPIRY, false));

        // ASSERT
        assertThat(result.batchCreated()).isTrue();
        assertThat(result.receipt().batch().quantity()).isEqualTo(100);
        assertThat(result.receipt().batch().batchNumber()).isEqualTo("L001");
        assertThat(result.receipt().batch().expiryDate()).isEqualTo(EXPIRY);
        ArgumentCaptor<Medication> created = ArgumentCaptor.captor();
        verify(medications).insertIfAbsent(created.capture());
        assertThat(created.getValue()).usingRecursiveComparison().isEqualTo(medication(false));
        verifyMovement(100);
    }

    @ParameterizedTest(name = "{displayName} [{0} + {1} = {2}]")
    @DisplayName("ac-3-e16-e18-add-quantity-to-known-batch-unit-test")
    @CsvSource({"100, 40, 140", "0, 40, 40", "2147483646, 1, 2147483647"})
    void addsQuantityToKnownBatch(int current, int received, int expected) {
        // ARRANGE
        givenKnownBatch(medication(false), current);

        // ACT
        ReceiptResult result = service.recordReceipt(receipt(received, EXPIRY, false));

        // ASSERT
        assertThat(result.batchCreated()).isFalse();
        assertThat(result.receipt().batch().quantity()).isEqualTo(expected);
        verify(medications, never()).insertIfAbsent(any());
        verifyMovement(received);
    }

    @Test
    @DisplayName("ac-4-refuse-expired-batch-unit-test")
    void refusesExpiredBatch() {
        // ARRANGE
        ReceiptRequest request = receipt(100, TODAY.minusDays(1), false);

        // ACT and ASSERT
        assertRefused(request, InvalidDataException.class, "expiryDate");
        verifyNoInteractions(medications, batches);
    }

    @Test
    @DisplayName("ac-5-accept-batch-expiring-today-unit-test")
    void acceptsBatchExpiringToday() {
        // ARRANGE
        givenKnownMedication(medication(false));

        // ACT
        ReceiptResult result = service.recordReceipt(receipt(100, TODAY, false));

        // ASSERT
        assertThat(result.receipt().batch().expiryDate()).isEqualTo(TODAY);
    }

    @ParameterizedTest(name = "{displayName} [{0}]")
    @DisplayName("ac-6-refuse-non-positive-quantity-unit-test")
    @ValueSource(ints = {0, -5})
    void refusesNonPositiveQuantity(int quantity) {
        // ARRANGE
        ReceiptRequest request = receipt(quantity, EXPIRY, false);

        // ACT and ASSERT
        assertRefused(request, InvalidDataException.class, "quantity");
        verifyNoInteractions(medications, batches);
    }

    @Test
    @DisplayName("ac-11-refuse-conflicting-expiry-date-unit-test")
    void refusesConflictingExpiryDate() {
        // ARRANGE
        Batch batch = givenKnownBatch(medication(false), 100);

        // ACT and ASSERT
        assertRefused(receipt(40, EXPIRY.plusMonths(3), false), DataConflictException.class, "expiryDate");
        assertThat(batch.getQuantity()).isEqualTo(100);
        assertThat(batch.getExpiryDate()).isEqualTo(EXPIRY);
    }

    @ParameterizedTest(name = "{displayName} [recorded={0}]")
    @DisplayName("ac-12-refuse-conflicting-prescription-flag-unit-test")
    @ValueSource(booleans = {true, false})
    void refusesConflictingPrescriptionFlag(boolean recorded) {
        // ARRANGE
        Medication medication = medication(recorded);
        givenKnownMedication(medication);

        // ACT and ASSERT
        assertRefused(receipt(40, EXPIRY, !recorded), DataConflictException.class, "requiresPrescription");
        assertThat(medication).usingRecursiveComparison().isEqualTo(medication(recorded));
        verify(batches, never()).save(any());
    }

    @Test
    @DisplayName("ac-13-replace-price-and-threshold-unit-test")
    void replacesPriceAndThreshold() {
        // ARRANGE
        Medication medication = medication(false);
        medication.setUnitPriceCents(900);
        medication.setMinThreshold(3);
        givenKnownBatch(medication, 100);

        // ACT
        ReceiptResult result = service.recordReceipt(receipt(40, EXPIRY, false));

        // ASSERT
        assertThat(result.receipt().medication().unitPrice()).isEqualTo(1250);
        assertThat(result.receipt().medication().minThreshold()).isEqualTo(10);
        assertThat(medication.getUnitPriceCents()).isEqualTo(1250);
        assertThat(medication.getMinThreshold()).isEqualTo(10);
    }

    @Test
    @DisplayName("ac-16-refuse-quantity-above-maximum-before-conflicts-unit-test")
    void refusesQuantityAboveMaximumBeforeConflicts() {
        // ARRANGE
        Batch batch = givenKnownBatch(medication(false), Integer.MAX_VALUE);

        // ACT and ASSERT
        assertRefused(receipt(1, EXPIRY.plusMonths(3), true), InvalidDataException.class, "quantity");
        assertThat(batch.getQuantity()).isEqualTo(Integer.MAX_VALUE);
    }

    private void givenKnownMedication(Medication medication) {
        when(medications.findByNameAndDosageAndFormForUpdate("Doliprane", "500 mg", "tablet"))
                .thenReturn(Optional.of(medication));
    }

    private Batch givenKnownBatch(Medication medication, int quantity) {
        givenKnownMedication(medication);
        Batch batch = new Batch();
        batch.setMedication(medication);
        batch.setBatchNumber("L001");
        batch.setExpiryDate(EXPIRY);
        batch.setQuantity(quantity);
        when(batches.findByBatchNumberForUpdate(medication, "L001")).thenReturn(Optional.of(batch));
        return batch;
    }

    private void assertRefused(ReceiptRequest request, Class<? extends BusinessException> type, String field) {
        assertThatThrownBy(() -> service.recordReceipt(request))
                .isInstanceOfSatisfying(type, exception -> assertThat(exception.getFieldErrors())
                        .extracting(FieldErrorDetail::field).isEqualTo(List.of(field)));
        verifyNoInteractions(movements);
    }

    private void verifyMovement(int quantity) {
        ArgumentCaptor<StockMovement> recorded = ArgumentCaptor.captor();
        verify(movements).save(recorded.capture());
        assertThat(recorded.getValue().getQuantity()).isEqualTo(quantity);
        assertThat(recorded.getValue().getReceivedAt()).isEqualTo(NOW);
        assertThat(recorded.getValue().getBatch().getBatchNumber()).isEqualTo("L001");
    }

    private static Medication medication(boolean requiresPrescription) {
        Medication medication = new Medication();
        medication.setName("Doliprane");
        medication.setDosage("500 mg");
        medication.setForm("tablet");
        medication.setMinThreshold(10);
        medication.setUnitPriceCents(1250);
        medication.setRequiresPrescription(requiresPrescription);
        return medication;
    }

    private static ReceiptRequest receipt(int quantity, LocalDate expiryDate, boolean requiresPrescription) {
        return new ReceiptRequest("Doliprane", "500 mg", "tablet", "L001", expiryDate, quantity, 10, 1250L,
                requiresPrescription);
    }
}
