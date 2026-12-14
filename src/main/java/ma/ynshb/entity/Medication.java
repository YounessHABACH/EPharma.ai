package ma.ynshb.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Medication of the catalog, identified by its name, dosage and form regardless of letter case. */
@Entity
@Table(name = "medications")
@Getter
@Setter
@NoArgsConstructor
public class Medication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, length = 100)
    private String dosage;

    /** Pharmaceutical form as free text, e.g. tablet or syrup. */
    @Column(nullable = false, length = 100)
    private String form;

    @Column(nullable = false)
    private int minThreshold;

    /** Price of one unit, in integer cents. */
    @Column(nullable = false)
    private long unitPriceCents;

    @Column(nullable = false)
    private boolean requiresPrescription;
}
