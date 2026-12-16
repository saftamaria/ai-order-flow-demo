package eu.medusastudio.demo.hotel.repository;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import eu.medusastudio.demo.hotel.catalog.Channel;
import eu.medusastudio.demo.hotel.model.Booking;

public interface BookingRepository extends JpaRepository<Booking, String> {

	/** One line of the revenue report: a channel, how many finished bookings, and what the hotel kept. */
	record ChannelRevenue(Channel channel, long bookings, long netRevenueCents, long commissionCents) {
	}

	/**
	 * Revenue by channel over the finished demo bookings since {@code after}. JPQL with a constructor expression:
	 * the database adds up the rows (GROUP BY) and Hibernate hands back ready-made records.
	 */
	@Query("""
			select new eu.medusastudio.demo.hotel.repository.BookingRepository$ChannelRevenue(
			  b.channel, count(b), sum(b.netRevenueCents), sum(b.commissionCents))
			from Booking b where b.createdAt > :after and b.netRevenueCents > 0
			group by b.channel order by b.channel""")
	List<ChannelRevenue> revenueByChannel(Instant after);

	@Transactional
	@Modifying
	@Query("delete from Booking b where b.createdAt < :before")
	int deleteOlderThan(Instant before);
}
