package ma.ynshb.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import ma.ynshb.entity.Medication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** Access to medications. */
public interface MedicationRepository extends JpaRepository<Medication, Long> {

    /**
     * Finds a medication by what identifies it, ignoring letter case, and locks it until the transaction ends.
     *
     * @param name   name without surrounding spaces
     * @param dosage dosage without surrounding spaces
     * @param form   pharmaceutical form without surrounding spaces
     * @return the locked medication, or empty if it is unknown
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select m from Medication m
            where lower(m.name) = lower(:name) and lower(m.dosage) = lower(:dosage) and lower(m.form) = lower(:form)
            """)
    Optional<Medication> findByNameAndDosageAndFormForUpdate(String name, String dosage, String form);

    /**
     * Inserts a medication unless the same one exists. If another transaction is inserting it, waits for that
     * transaction to end instead of failing on the unique index.
     *
     * @param medication medication to insert; its id is ignored and not filled in
     * @return 1 if the medication was inserted, 0 if it already existed
     */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO medications (name, dosage, form, min_threshold, unit_price_cents, requires_prescription)
            VALUES (:#{#medication.name}, :#{#medication.dosage}, :#{#medication.form},
                    :#{#medication.minThreshold}, :#{#medication.unitPriceCents}, :#{#medication.requiresPrescription})
            ON CONFLICT (lower(name), lower(dosage), lower(form)) DO NOTHING
            """)
    int insertIfAbsent(Medication medication);
}
