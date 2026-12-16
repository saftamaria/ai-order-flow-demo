package eu.medusastudio.demo.logistics.web;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import eu.medusastudio.demo.logistics.steps.InvalidShipmentException;

/**
 * The logistics demo's own errors, as JSON in the same shape as the shop's. Validation errors (@Valid), bad JSON
 * and the try limit (HTTP 429) are shared by every demo and handled by the shop's ApiExceptionHandler.
 */
@RestControllerAdvice
public class LogisticsExceptionHandler {

	@ExceptionHandler(InvalidShipmentException.class)
	public ResponseEntity<Map<String, Object>> invalid(InvalidShipmentException e) {
		return ResponseEntity.badRequest()
				.body(Map.of("error", "invalid_order", "fields", Map.of(e.getField(), e.getMessage())));
	}

	@ExceptionHandler(ShipmentNotFoundException.class)
	public ResponseEntity<Map<String, Object>> notFound(ShipmentNotFoundException e) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "not_found", "message", e.getMessage()));
	}
}
