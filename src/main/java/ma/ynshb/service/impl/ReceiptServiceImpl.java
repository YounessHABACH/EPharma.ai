package ma.ynshb.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import ma.ynshb.dto.ReceiptRequest;
import ma.ynshb.dto.ReceiptResult;
import ma.ynshb.entity.Batch;
import ma.ynshb.entity.Medication;
import ma.ynshb.exception.BatchExpiredException;
import ma.ynshb.exception.DataConflictException;
import ma.ynshb.exception.ExpiryDateConflictException;
import ma.ynshb.exception.MultipleConflictsException;
import ma.ynshb.exception.PrescriptionFlagConflictException;
import ma.ynshb.exception.QuantityNotPositiveException;
import ma.ynshb.exception.StockCapacityExceededException;
import ma.ynshb.mapper.ReceiptMapper;
import ma.ynshb.repository.BatchRepository;
import ma.ynshb.repository.MedicationRepository;
import ma.ynshb.repository.StockMovementRepository;
import ma.ynshb.service.ReceiptService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Default {@link ReceiptService}. Every receipt locks its medication, then its batch, so simultaneous receipts of the
 * same medication run one after the other.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReceiptServiceImpl implements ReceiptService {

    private final MedicationRepository medicationRepository;
    private final BatchRepository batchRepository;
    private final StockMovementRepository stockMovementRepository;
    private final ReceiptMapper receiptMapper;
    private final Clock clock;

    @Override
    @Transactional
    public ReceiptResult recordReceipt(ReceiptRequest request) {
        checkQuantityIsPositive(request);
        checkNotExpired(request);

        Medication medication = findOrCreateMedication(request);
        Optional<Batch> knownBatch =
                batchRepository.findByBatchNumberForUpdate(medication, request.batchNumber());
        // An invalid receipt is refused as such even if it also conflicts, so the capacity is checked first.
        knownBatch.ifPresent(batch -> checkCapacity(batch, request));
        checkNoConflict(findConflicts(medication, knownBatch.orElse(null), request));

        receiptMapper.updateMedication(request, medication);
        Batch batch = knownBatch
                .map(known -> addStock(known, request))
                .orElseGet(() -> batchRepository.save(receiptMapper.toBatch(request, medication)));
        stockMovementRepository.save(receiptMapper.toStockMovement(batch, request.quantity(), clock.instant()));
        return new ReceiptResult(knownBatch.isEmpty(), receiptMapper.toResponse(batch));
    }

    private static void checkQuantityIsPositive(ReceiptRequest request) {
        if (request.quantity() <= 0) {
            throw new QuantityNotPositiveException("The quantity received must be greater than 0");
        }
    }

    private void checkNotExpired(ReceiptRequest request) {
        if (request.expiryDate().isBefore(LocalDate.now(clock))) {
            throw new BatchExpiredException("The batch expired on " + request.expiryDate());
        }
    }

    private Medication findOrCreateMedication(ReceiptRequest request) {
        return findMedication(request).orElseGet(() -> {
            // Another receipt may create it in the meantime: whoever inserted it, the second search finds it.
            medicationRepository.insertIfAbsent(receiptMapper.toMedication(request));
            return findMedication(request).orElseThrow();
        });
    }

    private Optional<Medication> findMedication(ReceiptRequest request) {
        return medicationRepository.findByNameAndDosageAndFormForUpdate(
                request.name(), request.dosage(), request.form());
    }

    private static void checkCapacity(Batch batch, ReceiptRequest request) {
        int remaining = Integer.MAX_VALUE - batch.getQuantity();
        if (request.quantity() > remaining) {
            throw new StockCapacityExceededException(
                    "The batch can receive at most " + remaining + " more units");
        }
    }

    private static List<DataConflictException> findConflicts(
            Medication medication, Batch knownBatch, ReceiptRequest request) {
        List<DataConflictException> conflicts = new ArrayList<>();
        if (knownBatch != null && !knownBatch.getExpiryDate().equals(request.expiryDate())) {
            conflicts.add(new ExpiryDateConflictException(
                    "The batch is already recorded with expiration date " + knownBatch.getExpiryDate()));
        }
        if (medication.isRequiresPrescription() != request.requiresPrescription()) {
            conflicts.add(new PrescriptionFlagConflictException("The medication is already recorded as "
                    + (medication.isRequiresPrescription() ? "requiring" : "not requiring") + " a prescription"));
        }
        return conflicts;
    }

    private static void checkNoConflict(List<DataConflictException> conflicts) {
        if (conflicts.size() > 1) {
            throw new MultipleConflictsException(conflicts);
        }
        if (!conflicts.isEmpty()) {
            throw conflicts.getFirst();
        }
    }

    private static Batch addStock(Batch batch, ReceiptRequest request) {
        batch.setQuantity(batch.getQuantity() + request.quantity());
        return batch;
    }
}
