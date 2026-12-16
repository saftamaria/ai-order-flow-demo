package eu.medusastudio.demo.hotel.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import eu.medusastudio.demo.hotel.catalog.RoomType;
import eu.medusastudio.demo.hotel.model.RoomNight;

public interface RoomNightRepository extends JpaRepository<RoomNight, Long> {

	/** The nights from {@code from} up to, not including, {@code to}: a stay of 3 nights is check-in + 0, 1, 2. */
	@Query("select n from RoomNight n where n.roomType = :type and n.night >= :from and n.night < :to order by n.night")
	List<RoomNight> nights(RoomType type, LocalDate from, LocalDate to);

	@Query("select n from RoomNight n where n.night >= :from and n.night < :to order by n.night, n.roomType")
	List<RoomNight> allNights(LocalDate from, LocalDate to);

	@Query("select max(n.night) from RoomNight n")
	Optional<LocalDate> lastNight();

	/**
	 * Takes one room for one night in ONE SQL statement, and only if one is left:
	 * UPDATE room_nights SET rooms_left = rooms_left - 1 WHERE room_type = ? AND night = ? AND rooms_left >= 1.
	 * Two guests booking the last room at the same moment (one on the website, one on Booking.com) can never both
	 * get it: the second UPDATE finds rooms_left = 0 and changes nothing. Returns 1 if it worked, 0 if not.
	 */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("update RoomNight n set n.roomsLeft = n.roomsLeft - 1 where n.roomType = :type and n.night = :night and n.roomsLeft >= 1")
	int takeOne(RoomType type, LocalDate night);

	@Modifying
	@Query("update RoomNight n set n.roomsLeft = n.seededLeft")
	int resetAll();

	@Modifying
	@Query("delete from RoomNight n where n.night < :before")
	int deleteBefore(LocalDate before);
}
