package eu.medusastudio.demo.shop.repository;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import eu.medusastudio.demo.shop.model.DemoOrder;

public interface OrderRepository extends JpaRepository<DemoOrder, String> {

	long countByCreatedAtAfter(Instant after);

	@Transactional
	@Modifying
	@Query("delete from DemoOrder o where o.createdAt < :before")
	int deleteOlderThan(Instant before);
}
