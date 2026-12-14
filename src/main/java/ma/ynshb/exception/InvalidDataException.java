package ma.ynshb.exception;

import lombok.experimental.StandardException;

/** Base of the exceptions raised when submitted data is not acceptable. */
@StandardException
public abstract class InvalidDataException extends BusinessException {
}
