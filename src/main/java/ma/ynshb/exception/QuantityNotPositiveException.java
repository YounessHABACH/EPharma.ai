package ma.ynshb.exception;

import java.util.List;
import lombok.experimental.StandardException;
import ma.ynshb.dto.FieldErrorDetail;

/** Raised when the quantity received is zero or negative. */
@StandardException
public class QuantityNotPositiveException extends InvalidDataException {

    @Override
    public ErrorCode getErrorCode() {
        return ErrorCode.QUANTITY_NOT_POSITIVE;
    }

    @Override
    public List<FieldErrorDetail> getFieldErrors() {
        return List.of(new FieldErrorDetail("quantity", getMessage()));
    }
}
