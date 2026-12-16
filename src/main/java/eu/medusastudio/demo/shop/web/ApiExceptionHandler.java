package eu.medusastudio.demo.shop.web;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import eu.medusastudio.demo.core.ratelimit.LimitReachedException;
import eu.medusastudio.demo.shop.steps.InvalidOrderException;

/** Turns exceptions into clear JSON answers with the right HTTP code. */
@RestControllerAdvice
public class ApiExceptionHandler {

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<Map<String, Object>> invalid(MethodArgumentNotValidException e) {
		Map<String, String> fields = new LinkedHashMap<>();
		e.getBindingResult().getFieldErrors().forEach(f -> fields.putIfAbsent(f.getField(), f.getDefaultMessage()));
		return ResponseEntity.badRequest().body(Map.of("error", "invalid_order", "fields", fields));
	}

	@ExceptionHandler(InvalidOrderException.class)
	public ResponseEntity<Map<String, Object>> invalid(InvalidOrderException e) {
		return ResponseEntity.badRequest()
				.body(Map.of("error", "invalid_order", "fields", Map.of(e.getField(), e.getMessage())));
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<Map<String, Object>> unreadable() {
		return ResponseEntity.badRequest().body(Map.of("error", "invalid_json",
				"message", "The request body is not valid JSON for an order."));
	}

	@ExceptionHandler(LimitReachedException.class)
	public ResponseEntity<Map<String, Object>> limit(LimitReachedException e) {
		long hours = e.getWindow().toHours();
		return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
				.header(HttpHeaders.RETRY_AFTER, String.valueOf(e.getWindow().toSeconds()))
				.body(Map.of("error", "limit_reached",
						"title", "You have used both tries of this demo from this connection.",
						"message", "To protect the demo, each IP address gets " + e.getMax() + " tries of each demo per " + hours
								+ " hours. You can still review the steps of your last run, try one of the other demos, or download "
								+ "the code from GitHub and run it on your own computer with no limits."));
	}

	@ExceptionHandler(OrderNotFoundException.class)
	public ResponseEntity<Map<String, Object>> notFound(OrderNotFoundException e) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "not_found", "message", e.getMessage()));
	}
}
