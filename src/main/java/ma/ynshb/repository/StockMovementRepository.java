package ma.ynshb.repository;

import ma.ynshb.entity.StockMovement;
import org.springframework.data.jpa.repository.JpaRepository;

/** Access to stock movements. */
public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {
}
