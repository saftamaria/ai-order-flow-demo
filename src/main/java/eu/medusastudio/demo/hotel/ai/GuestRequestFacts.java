package eu.medusastudio.demo.hotel.ai;

import java.util.Set;
import java.util.stream.Collectors;

import eu.medusastudio.demo.hotel.catalog.HotelOption;
import eu.medusastudio.demo.hotel.catalog.RoomType;

/**
 * Everything the model is told about a special request: the request itself, the room and the options already
 * booked. Never the guest's name: personal data stays on the server.
 *
 * @param request the guest's words, already cut to {@link #MAX_REQUEST} characters and cleaned of control characters
 */
public record GuestRequestFacts(String request, RoomType roomType, int nights, int guests, Set<HotelOption> booked) {

	public static final int MAX_REQUEST = 300;

	/** Cuts the text to MAX_REQUEST characters and drops control characters (new lines become spaces). */
	public static String clean(String text) {
		if (text == null) {
			return "";
		}
		String s = text.replaceAll("[\\p{Cc}\\p{Cf}&&[^\\u200D]]+", " ").replaceAll("\\s+", " ").strip();
		return s.length() > MAX_REQUEST ? s.substring(0, MAX_REQUEST) : s;
	}

	/** Same request and same booked options = same answer, so it can be reused (mode CACHED). */
	public String cacheKey() {
		return HotelRules.normalise(request) + "|" + booked.stream().map(Enum::name).sorted().collect(Collectors.joining(","));
	}
}
