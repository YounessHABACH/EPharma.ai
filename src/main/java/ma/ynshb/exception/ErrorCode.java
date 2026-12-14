package ma.ynshb.exception;

/** Unique codes that identify errors for API clients. */
public enum ErrorCode {
    /** One or more request fields are missing, malformed or out of range. */
    VALIDATION_FAILED,
    /** The request cannot be read or is not supported by the endpoint. */
    INVALID_REQUEST,
    /** The batch received has expired. */
    BATCH_EXPIRED,
    /** The quantity received is zero or negative. */
    QUANTITY_NOT_POSITIVE,
    /** The stock of the batch would exceed the storable maximum. */
    STOCK_CAPACITY_EXCEEDED,
    /** The known batch has another expiration date. */
    EXPIRY_DATE_CONFLICT,
    /** The known medication has another prescription flag. */
    PRESCRIPTION_FLAG_CONFLICT,
    /** Several fields conflict with the recorded data. */
    MULTIPLE_CONFLICTS,
    /** Unexpected failure. */
    INTERNAL_ERROR
}
