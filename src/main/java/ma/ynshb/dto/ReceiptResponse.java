package ma.ynshb.dto;

/**
 * State of the medication and batch after a receipt.
 *
 * @param medication medication received
 * @param batch      batch received, with its resulting quantity
 */
public record ReceiptResponse(MedicationResponse medication, BatchResponse batch) {
}
