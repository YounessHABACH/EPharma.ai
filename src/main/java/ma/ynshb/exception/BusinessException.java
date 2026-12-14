package ma.ynshb.exception;

import java.util.List;
import lombok.experimental.StandardException;
import ma.ynshb.dto.FieldErrorDetail;

/** Base of the exceptions raised when a business rule is violated. Its message is shown to API clients. */
@StandardException
public abstract class BusinessException extends RuntimeException {

    /**
     * Identifies the violated rule.
     *
     * @return the unique error code
     */
    public abstract ErrorCode getErrorCode();

    /**
     * Names the request fields that violate the rule.
     *
     * @return the fields at fault
     */
    public abstract List<FieldErrorDetail> getFieldErrors();
}
