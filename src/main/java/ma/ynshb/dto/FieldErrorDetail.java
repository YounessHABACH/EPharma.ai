package ma.ynshb.dto;

/**
 * Error on one request field.
 *
 * @param field   name of the field at fault
 * @param message what is wrong with it
 */
public record FieldErrorDetail(String field, String message) {
}
