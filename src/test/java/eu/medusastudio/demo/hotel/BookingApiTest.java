package eu.medusastudio.demo.hotel;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

@SpringBootTest
@AutoConfigureMockMvc
class BookingApiTest {

	@Autowired
	MockMvc mvc;

	/** A Monday a few weeks ahead: a quiet night, so a double room is always free. */
	static String quietMonday(int weeksAhead) {
		LocalDate d = LocalDate.now(ZoneOffset.UTC).plusWeeks(weeksAhead);
		while (d.getDayOfWeek() != DayOfWeek.MONDAY) {
			d = d.plusDays(1);
		}
		return d.toString();
	}

	static String booking(String checkIn, String room, int nights, int guests, String request) {
		return """
				{ "roomType": "%s", "checkIn": "%s", "nights": %d, "guests": %d, "options": ["breakfast"],
				  "channel": "booking", "guestName": "Jo Demo", "specialRequest": "%s" }""".formatted(room, checkIn, nights,
				guests, request);
	}

	private static MockHttpServletRequestBuilder post(String path, String ip, String json) {
		return MockMvcRequestBuilders.post(path)
				.contentType(MediaType.APPLICATION_JSON).content(json).with(r -> {
					r.setRemoteAddr(ip);
					return r;
				});
	}

	private static MockHttpServletRequestBuilder limits(String ip, String demo) {
		return get("/api/limits/me").param("demo", demo).with(r -> {
			r.setRemoteAddr(ip);
			return r;
		});
	}

	@Test
	void theCatalogListsRoomsOptionsChannelsAndFourWeeks() throws Exception {
		mvc.perform(get("/api/hotel/catalog")).andExpect(status().isOk())
				.andExpect(jsonPath("$.totalRooms").value(40))
				.andExpect(jsonPath("$.rooms", hasSize(3)))
				.andExpect(jsonPath("$.options", hasSize(4)))
				.andExpect(jsonPath("$.channels", hasSize(3)))
				.andExpect(jsonPath("$.calendar", hasSize(28)))
				.andExpect(jsonPath("$.calendar[0].left.family").exists());
	}

	@Test
	void twoBookingsThen429AndTheShopStillHasItsOwnTries() throws Exception {
		String ip = "192.0.2.110";
		String json = booking(quietMonday(3), "double", 2, 2, "We arrive around 11 pm.");
		mvc.perform(post("/api/bookings", ip, json)).andExpect(status().isCreated())
				.andExpect(header().string("Location", startsWith("/api/bookings/BOOK-")))
				.andExpect(jsonPath("$.remaining").value(1));
		mvc.perform(post("/api/bookings", ip, json)).andExpect(status().isCreated()).andExpect(jsonPath("$.remaining").value(0));
		mvc.perform(post("/api/bookings", ip, json)).andExpect(status().isTooManyRequests())
				.andExpect(header().exists("Retry-After"))
				.andExpect(jsonPath("$.error").value("limit_reached"));
		mvc.perform(limits(ip, "hotel")).andExpect(jsonPath("$.remaining").value(0));

		// The hotel's tries are its own: the shop and the logistics demo are untouched.
		mvc.perform(limits(ip, "shop")).andExpect(jsonPath("$.remaining").value(2));
		mvc.perform(limits(ip, "logistics")).andExpect(jsonPath("$.remaining").value(2));
		mvc.perform(post("/api/orders", ip, """
				{ "productId": "slide-pack", "quantity": 1, "customerName": "Jo Demo" }""")).andExpect(status().isCreated());
	}

	@Test
	void aWrongBookingGets400AndCostsNoTry() throws Exception {
		String ip = "192.0.2.120";
		String monday = quietMonday(3);
		mvc.perform(post("/api/bookings", ip, booking(monday, "double", 9, 2, "Hi")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("invalid_order"))
				.andExpect(jsonPath("$.fields.nights").exists());
		mvc.perform(post("/api/bookings", ip, booking(monday, "single", 2, 2, "Hi")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.guests").exists());
		mvc.perform(post("/api/bookings", ip, booking(monday, "penthouse", 2, 2, "Hi")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.roomType").exists());
		mvc.perform(post("/api/bookings", ip, booking("2020-01-01", "double", 2, 2, "Hi")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.checkIn").exists());
		mvc.perform(post("/api/bookings", ip, booking("next week", "double", 2, 2, "Hi")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.checkIn").exists());
		mvc.perform(post("/api/bookings", ip, booking(monday, "double", 2, 2, "x".repeat(281))))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.specialRequest").exists());
		mvc.perform(post("/api/bookings", ip, booking(monday, "double", 2, 2, "")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.specialRequest").exists());
		mvc.perform(post("/api/bookings", ip, "not json")).andExpect(status().isBadRequest());
		mvc.perform(limits(ip, "hotel")).andExpect(jsonPath("$.remaining").value(2));
	}

	@Test
	void unknownBookingIs404() throws Exception {
		mvc.perform(get("/api/bookings/BOOK-0")).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.error").value("not_found"));
		mvc.perform(get("/api/bookings/BOOK-0/events")).andExpect(status().isNotFound());
	}

	@Test
	void theHotelPageIsServedAtSlashHotel() throws Exception {
		mvc.perform(get("/hotel")).andExpect(status().is3xxRedirection());
		mvc.perform(get("/hotel/")).andExpect(status().isOk());
	}
}
