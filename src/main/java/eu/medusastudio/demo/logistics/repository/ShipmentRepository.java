package eu.medusastudio.demo.logistics.repository;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import eu.medusastudio.demo.logistics.Destination;
import eu.medusastudio.demo.logistics.model.Shipment;

public interface ShipmentRepository extends JpaRepository<Shipment, String> {

	/** The finished shipments to one country: what the country report adds up. */
	List<Shipment> findByDestinationAndFinishedAtIsNotNull(Destination destination);

	@Transactional
	@Modifying
	@Query("delete from Shipment s where s.createdAt < :before")
	int deleteOlderThan(Instant before);
}
