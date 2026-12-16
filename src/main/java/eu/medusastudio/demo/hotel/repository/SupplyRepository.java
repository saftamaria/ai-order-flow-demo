package eu.medusastudio.demo.hotel.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import eu.medusastudio.demo.hotel.model.Supply;

public interface SupplyRepository extends JpaRepository<Supply, String> {

	/** Same guarded UPDATE as the rooms: take {@code n} only if there are at least {@code n}. 1 = done, 0 = not enough. */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("update Supply s set s.quantity = s.quantity - :n where s.id = :id and s.quantity >= :n")
	int take(String id, int n);

	@Modifying
	@Query("update Supply s set s.quantity = s.initialQuantity")
	int restockAll();
}
