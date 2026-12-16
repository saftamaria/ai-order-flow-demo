package eu.medusastudio.demo.hotel.model;

/** Where a booking is in its life, from the request to the night after check-out. */
public enum BookingStatus {
	RECEIVED, ROOM_BLOCKED, WAITING_LIST, SUPPLIES_RESERVED, COSTED, REQUEST_READ, CONFIRMED, HOUSEKEEPING_PLANNED,
	CHECKED_OUT, COMPLETED
}
