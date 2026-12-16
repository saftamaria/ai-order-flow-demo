package eu.medusastudio.demo.hotel.web;

public class BookingNotFoundException extends RuntimeException {

	public BookingNotFoundException(String id) {
		super("There is no demo booking " + id + ". Bookings are deleted after 24 hours.");
	}
}
