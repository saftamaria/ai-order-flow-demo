package eu.medusastudio.demo.hotel.model;

import java.time.LocalDate;

import eu.medusastudio.demo.hotel.catalog.RoomType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * How many rooms of one kind are still free on one night: one row per room type per night, in the table
 * "room_nights". This one number is what the hotel website, Booking.com and Expedia all sell from, which is why a
 * booking from any of them takes the room away from the other two at the same moment.
 */
@Entity
@Table(name = "room_nights")
public class RoomNight {

	@Id
	@GeneratedValue
	private Long id;

	@Enumerated(EnumType.STRING)
	private RoomType roomType;

	private LocalDate night;

	private int roomsLeft;

	/** What the demo started with for this night (other guests already booked), restored every hour. */
	private int seededLeft;

	protected RoomNight() {
	}

	public RoomNight(RoomType roomType, LocalDate night, int roomsLeft) {
		this.roomType = roomType;
		this.night = night;
		this.roomsLeft = roomsLeft;
		this.seededLeft = roomsLeft;
	}

	public RoomType getRoomType() {
		return roomType;
	}

	public LocalDate getNight() {
		return night;
	}

	public int getRoomsLeft() {
		return roomsLeft;
	}
}
