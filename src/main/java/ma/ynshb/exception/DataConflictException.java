package ma.ynshb.exception;

import lombok.experimental.StandardException;

/** Base of the exceptions raised when submitted data contradicts recorded data. */
@StandardException
public abstract class DataConflictException extends BusinessException {
}
