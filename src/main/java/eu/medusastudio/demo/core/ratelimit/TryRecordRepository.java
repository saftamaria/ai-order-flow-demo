package eu.medusastudio.demo.core.ratelimit;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Spring Data writes the SQL for these methods from their names. */
public interface TryRecordRepository extends JpaRepository<TryRecord, Long> {

	long countByIpHashAndDemoAndUsedAtAfter(String ipHash, DemoKind demo, Instant after);

	long countByUsedAtAfter(Instant after);

	@Transactional
	@Modifying
	@Query("delete from TryRecord t where t.usedAt < :before")
	int deleteOlderThan(Instant before);
}
