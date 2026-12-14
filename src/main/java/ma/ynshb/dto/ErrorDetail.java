package ma.ynshb.dto;

import java.util.List;

/**
 * Error returned by the API.
 *
 * @param status  HTTP status code
 * @param code    unique code of the violated rule
 * @param message description of the error
 * @param errors  fields at fault, empty if the error is not about specific fields
 */
public record ErrorDetail(int status, String code, String message, List<FieldErrorDetail> errors) {
}
