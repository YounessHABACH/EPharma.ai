package ma.ynshb.exception;

import java.util.List;
import lombok.experimental.StandardException;
import ma.ynshb.dto.FieldErrorDetail;

/** Raised when the batch received expired before today. */
@StandardException
public class BatchExpiredException extends InvalidDataException {

    @Override
    public ErrorCode getErrorCode() {
        return ErrorCode.BATCH_EXPIRED;
    }

    @Override
    public List<FieldErrorDetail> getFieldErrors() {
        return List.of(new FieldErrorDetail("expiryDate", getMessage()));
    }
}
