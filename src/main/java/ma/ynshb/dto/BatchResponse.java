package ma.ynshb.dto;

import java.time.LocalDate;

/**
 * Batch as returned by the API.
 *
 * @param id          technical identifier
 * @param batchNumber manufacturer's batch number
 * @param expiryDate  expiration date
 * @param quantity    current stock of the batch
 */
public record BatchResponse(Long id, String batchNumber, LocalDate expiryDate, int quantity) {
}
