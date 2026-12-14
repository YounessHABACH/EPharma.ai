package ma.ynshb.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import ma.ynshb.dto.ReceiptRequest;
import ma.ynshb.dto.ReceiptResponse;
import ma.ynshb.dto.ReceiptResult;
import ma.ynshb.service.ReceiptService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoint for medication receipts. */
@RestController
@RequestMapping("/api/v1/receipts")
@RequiredArgsConstructor
public class ReceiptController {

    private final ReceiptService receiptService;

    /**
     * Records the receipt of one batch.
     *
     * @param request receipt
     * @return the resulting medication and batch, with status 201 if the batch is new or 200 if stock was added to it
     */
    @PostMapping
    public ResponseEntity<ReceiptResponse> recordReceipt(@Valid @RequestBody ReceiptRequest request) {
        ReceiptResult result = receiptService.recordReceipt(request);
        HttpStatus status = result.batchCreated() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.receipt());
    }
}
