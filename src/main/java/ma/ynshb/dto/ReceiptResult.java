package ma.ynshb.dto;

/**
 * Outcome of a recorded receipt.
 *
 * @param batchCreated {@code true} if the batch is new, {@code false} if stock was added to an existing one
 * @param receipt      resulting medication and batch
 */
public record ReceiptResult(boolean batchCreated, ReceiptResponse receipt) {
}
