package eu.medusastudio.demo.shop.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import eu.medusastudio.demo.shop.model.Product;

public interface ProductRepository extends JpaRepository<Product, String> {

	/**
	 * Takes {@code n} items off the shelf in ONE SQL statement, and only if there are enough:
	 * UPDATE stock SET quantity = quantity - n WHERE id = ? AND quantity >= n.
	 * Two orders at the same time can never both take the last projector. Returns 1 if it worked, 0 if not.
	 */
	@Modifying
	@Query("update Product p set p.quantity = p.quantity - :n where p.id = :id and p.quantity >= :n")
	int take(String id, int n);

	@Modifying
	@Query("update Product p set p.quantity = p.initialQuantity")
	int restockAll();
}
