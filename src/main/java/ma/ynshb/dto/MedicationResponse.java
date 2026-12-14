package ma.ynshb.dto;

/**
 * Medication as returned by the API.
 *
 * @param id                   technical identifier
 * @param name                 medication name
 * @param dosage               strength as free text
 * @param form                 pharmaceutical form as free text
 * @param minThreshold         minimum alert threshold
 * @param unitPrice            price of one unit in integer cents, e.g. {@code 1250} for 12.50
 * @param requiresPrescription whether a prescription is needed to dispense the medication
 */
public record MedicationResponse(
        Long id,
        String name,
        String dosage,
        String form,
        int minThreshold,
        long unitPrice,
        boolean requiresPrescription) {
}
