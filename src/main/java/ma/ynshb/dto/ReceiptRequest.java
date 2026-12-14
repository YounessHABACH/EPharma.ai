package ma.ynshb.dto;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import ma.ynshb.dto.deserializer.IsoDateDeserializer;
import ma.ynshb.dto.deserializer.StrictBooleanDeserializer;
import ma.ynshb.dto.deserializer.TextDeserializer;
import ma.ynshb.dto.deserializer.WholeIntegerDeserializer;
import ma.ynshb.dto.deserializer.WholeLongDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * Receipt of one batch. Surrounding spaces are removed from the text fields. A malformed value is read as
 * {@code null}, so the {@code @NotNull} and {@code @NotBlank} messages also describe the expected format.
 *
 * @param name                 medication name
 * @param dosage               strength as free text, e.g. {@code 500 mg}
 * @param form                 pharmaceutical form as free text, e.g. {@code tablet}
 * @param batchNumber          manufacturer's batch number
 * @param expiryDate           expiration date, today or later
 * @param quantity             units received
 * @param minThreshold         minimum alert threshold of the medication
 * @param unitPrice            price of one unit in integer cents, e.g. {@code 1250} for 12.50
 * @param requiresPrescription whether a prescription is needed to dispense the medication
 */
public record ReceiptRequest(
        @JsonDeserialize(using = TextDeserializer.class)
        @NotBlank(message = "must be a non-blank text")
        @Size(max = 255, message = "must not exceed {max} characters")
        @Pattern(regexp = PRINTABLE, message = "must not contain control characters")
        String name,

        @JsonDeserialize(using = TextDeserializer.class)
        @NotBlank(message = "must be a non-blank text")
        @Size(max = 100, message = "must not exceed {max} characters")
        @Pattern(regexp = PRINTABLE, message = "must not contain control characters")
        String dosage,

        @JsonDeserialize(using = TextDeserializer.class)
        @NotBlank(message = "must be a non-blank text")
        @Size(max = 100, message = "must not exceed {max} characters")
        @Pattern(regexp = PRINTABLE, message = "must not contain control characters")
        String form,

        @JsonDeserialize(using = TextDeserializer.class)
        @NotBlank(message = "must be a non-blank text")
        @Size(max = 100, message = "must not exceed {max} characters")
        @Pattern(regexp = PRINTABLE, message = "must not contain control characters")
        String batchNumber,

        @JsonDeserialize(using = IsoDateDeserializer.class)
        @NotNull(message = "must be an existing date in YYYY-MM-DD format")
        @FutureOrPresent(message = "must be today or later")
        LocalDate expiryDate,

        @JsonDeserialize(using = WholeIntegerDeserializer.class)
        @NotNull(message = "must be a whole number between 1 and 2147483647")
        @Positive(message = "must be greater than 0")
        Integer quantity,

        @JsonDeserialize(using = WholeIntegerDeserializer.class)
        @NotNull(message = "must be a whole number between 0 and 2147483647")
        @PositiveOrZero(message = "must be 0 or more")
        Integer minThreshold,

        @JsonDeserialize(using = WholeLongDeserializer.class)
        @NotNull(message = "must be a whole number of cents, e.g. 1250 for 12.50")
        @Positive(message = "must be greater than 0")
        Long unitPrice,

        @JsonDeserialize(using = StrictBooleanDeserializer.class)
        @NotNull(message = "must be true or false")
        Boolean requiresPrescription) {

    /** Excludes control characters and unpaired surrogates, which PostgreSQL cannot store reliably. */
    private static final String PRINTABLE = "[^\\p{Cc}\\p{Cs}]*";

    public ReceiptRequest {
        name = strip(name);
        dosage = strip(dosage);
        form = strip(form);
        batchNumber = strip(batchNumber);
    }

    private static String strip(String text) {
        return text == null ? null : text.strip();
    }
}
