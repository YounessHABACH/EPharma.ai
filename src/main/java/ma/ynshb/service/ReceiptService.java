package ma.ynshb.service;

import ma.ynshb.dto.ReceiptRequest;
import ma.ynshb.dto.ReceiptResult;

/** Records the medications delivered to the pharmacy. */
public interface ReceiptService {

    /**
     * Records the receipt of one batch: creates the medication and the batch if they are new, otherwise adds the
     * quantity to the batch and replaces the medication's price and threshold. Nothing changes if it is refused.
     *
     * @param request receipt whose fields have been validated
     * @return the resulting medication and batch
     * @throws ma.ynshb.exception.InvalidDataException  if the batch has expired, or the quantity is not positive or
     *                                                  exceeds what can be stored
     * @throws ma.ynshb.exception.DataConflictException if the expiration date or prescription flag differs from the
     *                                                  recorded one
     */
    ReceiptResult recordReceipt(ReceiptRequest request);
}
