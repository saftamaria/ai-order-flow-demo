package eu.medusastudio.demo.hotel.web;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import eu.medusastudio.demo.hotel.steps.InvalidBookingException;

/**
 * The hotel's own errors as JSON, in the same shape as the shop's: {"error": "invalid_order", "fields": {...}}, so the
 * pages read them the same way. The shared errors (validation annotations, bad JSON, the try limit) are answered by
 * the shared ApiExceptionHandler.
 */
@RestControllerAdvice
public class HotelExceptionHandler {

	@ExceptionHandler(InvalidBookingException.class)
	public ResponseEntity<Map<String, Object>> invalid(InvalidBookingException e) {
		return ResponseEntity.badRequest()
				.body(Map.of("error", "invalid_order", "fields", Map.of(e.getField(), e.getMessage())));
	}

	@ExceptionHandler(BookingNotFoundException.class)
	public ResponseEntity<Map<String, Object>> notFound(BookingNotFoundException e) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "not_found", "message", e.getMessage()));
	}
}
