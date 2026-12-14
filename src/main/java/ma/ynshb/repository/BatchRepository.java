package ma.ynshb.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import ma.ynshb.entity.Batch;
import ma.ynshb.entity.Medication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

/** Access to batches. */
public interface BatchRepository extends JpaRepository<Batch, Long> {

    /**
     * Finds a batch of a medication ignoring letter case, and locks it until the transaction ends.
     *
     * @param medication  medication the batch belongs to
     * @param batchNumber batch number without surrounding spaces
     * @return the locked batch, or empty if it is unknown for this medication
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Batch b where b.medication = :medication and lower(b.batchNumber) = lower(:batchNumber)")
    Optional<Batch> findByBatchNumberForUpdate(Medication medication, String batchNumber);
}
