package ma.ynshb.exception;

import java.util.List;
import lombok.experimental.StandardException;
import ma.ynshb.dto.FieldErrorDetail;

/** Raised when a known medication is received with another prescription flag. */
@StandardException
public class PrescriptionFlagConflictException extends DataConflictException {

    @Override
    public ErrorCode getErrorCode() {
        return ErrorCode.PRESCRIPTION_FLAG_CONFLICT;
    }

    @Override
    public List<FieldErrorDetail> getFieldErrors() {
        return List.of(new FieldErrorDetail("requiresPrescription", getMessage()));
    }
}
