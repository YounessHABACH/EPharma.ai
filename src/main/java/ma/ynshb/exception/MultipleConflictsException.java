package ma.ynshb.exception;

import java.util.List;
import ma.ynshb.dto.FieldErrorDetail;

/** Raised when a receipt conflicts with recorded data on several fields, so that all of them are reported. */
public class MultipleConflictsException extends DataConflictException {

    private final List<DataConflictException> conflicts;

    /**
     * Groups several conflicts.
     *
     * @param conflicts conflicts found
     */
    public MultipleConflictsException(List<DataConflictException> conflicts) {
        super("Several fields conflict with the recorded data");
        this.conflicts = List.copyOf(conflicts);
    }

    @Override
    public ErrorCode getErrorCode() {
        return ErrorCode.MULTIPLE_CONFLICTS;
    }

    @Override
    public List<FieldErrorDetail> getFieldErrors() {
        return conflicts.stream().flatMap(conflict -> conflict.getFieldErrors().stream()).toList();
    }
}
