package ma.ynshb.mapper;

import java.time.Instant;
import ma.ynshb.dto.BatchResponse;
import ma.ynshb.dto.MedicationResponse;
import ma.ynshb.dto.ReceiptRequest;
import ma.ynshb.dto.ReceiptResponse;
import ma.ynshb.entity.Batch;
import ma.ynshb.entity.Medication;
import ma.ynshb.entity.StockMovement;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

/** Maps receipts to and from the entities they affect. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ReceiptMapper {

    /**
     * Creates the medication described by a receipt.
     *
     * @param request receipt
     * @return a new medication, not persisted
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "unitPriceCents", source = "unitPrice")
    Medication toMedication(ReceiptRequest request);

    /**
     * Replaces the price and threshold of a medication with those of a receipt, and nothing else.
     *
     * @param request    receipt
     * @param medication medication to update
     */
    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "unitPriceCents", source = "unitPrice")
    @Mapping(target = "minThreshold", source = "minThreshold")
    void updateMedication(ReceiptRequest request, @MappingTarget Medication medication);

    /**
     * Creates the batch described by a receipt, holding the quantity received.
     *
     * @param request    receipt
     * @param medication medication the batch belongs to
     * @return a new batch, not persisted
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "medication", source = "medication")
    Batch toBatch(ReceiptRequest request, Medication medication);

    /**
     * Creates the audit record of a receipt.
     *
     * @param batch      batch received
     * @param quantity   units received
     * @param receivedAt time of receipt
     * @return a new stock movement, not persisted
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "batch", source = "batch")
    @Mapping(target = "quantity", source = "quantity")
    StockMovement toStockMovement(Batch batch, Integer quantity, Instant receivedAt);

    /**
     * Describes a batch and its medication after a receipt.
     *
     * @param batch batch received
     * @return the response
     */
    @Mapping(target = "batch", source = "batch")
    ReceiptResponse toResponse(Batch batch);

    /**
     * Converts a medication.
     *
     * @param medication medication
     * @return the response
     */
    @Mapping(target = "unitPrice", source = "unitPriceCents")
    MedicationResponse toMedicationResponse(Medication medication);

    /**
     * Converts a batch.
     *
     * @param batch batch
     * @return the response
     */
    BatchResponse toBatchResponse(Batch batch);
}
