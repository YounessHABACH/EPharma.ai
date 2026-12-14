package ma.ynshb.exception;

import java.util.List;
import lombok.experimental.StandardException;
import ma.ynshb.dto.FieldErrorDetail;

/** Raised when a receipt would bring the stock of a batch above the storable maximum. */
@StandardException
public class StockCapacityExceededException extends InvalidDataException {

    @Override
    public ErrorCode getErrorCode() {
        return ErrorCode.STOCK_CAPACITY_EXCEEDED;
    }

    @Override
    public List<FieldErrorDetail> getFieldErrors() {
        return List.of(new FieldErrorDetail("quantity", getMessage()));
    }
}
