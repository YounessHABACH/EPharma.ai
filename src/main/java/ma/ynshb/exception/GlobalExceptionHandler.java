package ma.ynshb.exception;

import java.util.Comparator;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import ma.ynshb.dto.ErrorDetail;
import ma.ynshb.dto.FieldErrorDetail;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Translates every exception into an {@link ErrorDetail}. */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    /**
     * Handles data refused by a business rule.
     *
     * @param exception violated rule
     * @return a 400 response naming the fields at fault
     */
    @ExceptionHandler
    public ResponseEntity<ErrorDetail> handleInvalidData(InvalidDataException exception) {
        return toResponse(HttpStatus.BAD_REQUEST, exception);
    }

    /**
     * Handles data that contradicts recorded data.
     *
     * @param exception conflict found
     * @return a 409 response naming the conflicting fields
     */
    @ExceptionHandler
    public ResponseEntity<ErrorDetail> handleDataConflict(DataConflictException exception) {
        return toResponse(HttpStatus.CONFLICT, exception);
    }

    /**
     * Handles unexpected failures without exposing their cause to the client.
     *
     * @param exception failure
     * @return a 500 response
     */
    @ExceptionHandler
    public ResponseEntity<ErrorDetail> handleUnexpected(Exception exception) {
        log.error("Unexpected error", exception);
        return ResponseEntity.internalServerError().body(internalError(HttpStatus.INTERNAL_SERVER_ERROR));
    }

    /** Names every field refused by Bean Validation, in a stable order. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldErrorDetail> errors = exception.getFieldErrors().stream()
                .map(error -> new FieldErrorDetail(error.getField(), error.getDefaultMessage()))
                .sorted(Comparator.comparing(FieldErrorDetail::field).thenComparing(FieldErrorDetail::message))
                .toList();
        ErrorDetail body = new ErrorDetail(
                status.value(), ErrorCode.VALIDATION_FAILED.name(), "One or more fields are invalid", errors);
        return handleExceptionInternal(exception, body, headers, status, request);
    }

    /** Gives the errors raised by Spring MVC, such as unreadable JSON, the same body as the others. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception exception, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (status.is5xxServerError()) {
            log.error("Request processing failed", exception);
        }
        Object detail = body instanceof ErrorDetail ? body : toFrameworkError(status);
        return super.handleExceptionInternal(exception, detail, headers, status, request);
    }

    private static ErrorDetail toFrameworkError(HttpStatusCode status) {
        return status.is5xxServerError()
                ? internalError(status)
                : new ErrorDetail(status.value(), ErrorCode.INVALID_REQUEST.name(),
                        "The request cannot be read or is not supported", List.of());
    }

    private static ErrorDetail internalError(HttpStatusCode status) {
        return new ErrorDetail(status.value(), ErrorCode.INTERNAL_ERROR.name(), "An unexpected error occurred", List.of());
    }

    private static ResponseEntity<ErrorDetail> toResponse(HttpStatus status, BusinessException exception) {
        return ResponseEntity.status(status).body(new ErrorDetail(
                status.value(), exception.getErrorCode().name(), exception.getMessage(), exception.getFieldErrors()));
    }
}
