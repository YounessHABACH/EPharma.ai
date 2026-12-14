package ma.ynshb.exception;

import java.util.List;
import lombok.experimental.StandardException;
import ma.ynshb.dto.FieldErrorDetail;

/** Raised when a known batch is received with another expiration date. */
@StandardException
public class ExpiryDateConflictException extends DataConflictException {

    @Override
    public ErrorCode getErrorCode() {
        return ErrorCode.EXPIRY_DATE_CONFLICT;
    }

    @Override
    public List<FieldErrorDetail> getFieldErrors() {
        return List.of(new FieldErrorDetail("expiryDate", getMessage()));
    }
}
