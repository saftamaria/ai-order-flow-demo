package eu.medusastudio.demo.hotel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.ZoneOffset;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import eu.medusastudio.demo.hotel.catalog.RoomType;
import eu.medusastudio.demo.hotel.steps.AvailabilityService;
import eu.medusastudio.demo.hotel.steps.AvailabilityService.NightFullException;

@SpringBootTest
class AvailabilityServiceTest {

	@Autowired
	AvailabilityService availability;

	@Autowired
	HotelData hotelData;

	@AfterEach
	void reopen() {
		hotelData.reset();
	}

	@Test
	void theLastRoomIsSoldOnceAndTheCountNeverGoesBelowZero() {
		LocalDate night = LocalDate.now(ZoneOffset.UTC).plusDays(40);
		int left = availability.left(RoomType.FAMILY, night).orElseThrow();
		for (int i = 0; i < left; i++) {
			availability.block(RoomType.FAMILY, night, 1);
		}
		assertThat(availability.left(RoomType.FAMILY, night)).contains(0);
		assertThatThrownBy(() -> availability.block(RoomType.FAMILY, night, 1)).isInstanceOf(NightFullException.class);
		assertThat(availability.left(RoomType.FAMILY, night)).contains(0);
	}

	@Test
	void aStayIsHeldWholeOrNotAtAll() {
		LocalDate first = LocalDate.now(ZoneOffset.UTC).plusDays(50);
		LocalDate third = first.plusDays(2);
		int left = availability.left(RoomType.FAMILY, third).orElseThrow();
		for (int i = 0; i < left; i++) {
			availability.block(RoomType.FAMILY, third, 1);
		}
		int firstBefore = availability.left(RoomType.FAMILY, first).orElseThrow();

		// Nights 1 and 2 are free, night 3 is full: the rollback gives nights 1 and 2 back.
		assertThatThrownBy(() -> availability.block(RoomType.FAMILY, first, 3)).isInstanceOf(NightFullException.class);
		assertThat(availability.left(RoomType.FAMILY, first)).contains(firstBefore);
	}
}
