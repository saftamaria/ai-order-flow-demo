package eu.medusastudio.demo.logistics.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import eu.medusastudio.demo.logistics.model.Batch;

public interface BatchRepository extends JpaRepository<Batch, String> {

	/** The batches of one product, the one that expires first at the top (FEFO: first expired, first out). */
	List<Batch> findByProductIdOrderByExpiryAsc(String productId);

	/**
	 * Takes {@code n} jars from one batch in ONE SQL statement, and only if there are enough:
	 * UPDATE batches SET quantity = quantity - n WHERE code = ? AND quantity >= n.
	 * Two orders at the same moment can never both take the last jar. Returns 1 if it worked, 0 if not.
	 */
	@Modifying
	@Query("update Batch b set b.quantity = b.quantity - :n where b.code = :code and b.quantity >= :n")
	int take(String code, int n);

	/** An unopened return goes back to the batch it came from. */
	@Modifying
	@Query("update Batch b set b.quantity = b.quantity + :n where b.code = :code")
	int giveBack(String code, int n);

	@Modifying
	@Query("update Batch b set b.quantity = b.initialQuantity")
	int restockAll();
}
