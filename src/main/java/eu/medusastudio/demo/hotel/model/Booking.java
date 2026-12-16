package eu.medusastudio.demo.hotel.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

import eu.medusastudio.demo.core.ai.AiMode;
import eu.medusastudio.demo.hotel.ai.GuestAction;
import eu.medusastudio.demo.hotel.ai.HotelExtra;
import eu.medusastudio.demo.hotel.ai.RequestCategory;
import eu.medusastudio.demo.hotel.catalog.Channel;
import eu.medusastudio.demo.hotel.catalog.HotelOption;
import eu.medusastudio.demo.hotel.catalog.RoomType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One demo booking, a row in the table "bookings". Deleted after the retention window, like the shop's orders. */
@Entity
@Table(name = "bookings")
public class Booking {

	@Id
	private String id;

	/** The room actually held. Can differ from the requested one when that was full (see AvailabilityService). */
	@Enumerated(EnumType.STRING)
	private RoomType roomType;

	@Enumerated(EnumType.STRING)
	private RoomType requestedRoomType;

	private LocalDate checkIn;

	private int nights;

	private int guests;

	/** The ticked options, as their enum names separated by commas, e.g. "BREAKFAST,SPA". */
	private String options;

	@Enumerated(EnumType.STRING)
	private Channel channel;

	private String guestName;

	@Column(length = 300)
	private String specialRequest;

	@Enumerated(EnumType.STRING)
	private BookingStatus status;

	private String roomNumber;

	@Enumerated(EnumType.STRING)
	private RequestCategory requestCategory;

	@Enumerated(EnumType.STRING)
	private GuestAction guestAction;

	@Enumerated(EnumType.STRING)
	private HotelExtra offeredExtra;

	@Enumerated(EnumType.STRING)
	private AiMode aiMode;

	private long stayTotalCents;

	private long cityTaxCents;

	private long depositCents;

	private long commissionCents;

	/** What the hotel keeps: the stay without the city tax (that goes to the city), minus the commission. */
	private long netRevenueCents;

	private Instant createdAt;

	private Instant finishedAt;

	protected Booking() {
	}

	public Booking(String id, RoomType roomType, LocalDate checkIn, int nights, int guests, Set<HotelOption> options,
			Channel channel, String guestName, String specialRequest, Instant createdAt) {
		this.id = id;
		this.roomType = roomType;
		this.requestedRoomType = roomType;
		this.checkIn = checkIn;
		this.nights = nights;
		this.guests = guests;
		this.options = options.stream().map(Enum::name).sorted().collect(Collectors.joining(","));
		this.channel = channel;
		this.guestName = guestName;
		this.specialRequest = specialRequest;
		this.status = BookingStatus.RECEIVED;
		this.createdAt = createdAt;
	}

	public String getId() {
		return id;
	}

	public RoomType getRoomType() {
		return roomType;
	}

	public void setRoomType(RoomType roomType) {
		this.roomType = roomType;
	}

	public RoomType getRequestedRoomType() {
		return requestedRoomType;
	}

	public LocalDate getCheckIn() {
		return checkIn;
	}

	public LocalDate getCheckOut() {
		return checkIn.plusDays(nights);
	}

	public int getNights() {
		return nights;
	}

	public int getGuests() {
		return guests;
	}

	public Set<HotelOption> getOptions() {
		Set<HotelOption> set = EnumSet.noneOf(HotelOption.class);
		if (options != null && !options.isBlank()) {
			Arrays.stream(options.split(",")).map(HotelOption::valueOf).forEach(set::add);
		}
		return set;
	}

	public Channel getChannel() {
		return channel;
	}

	public String getGuestName() {
		return guestName;
	}

	public String getSpecialRequest() {
		return specialRequest;
	}

	public BookingStatus getStatus() {
		return status;
	}

	public void setStatus(BookingStatus status) {
		this.status = status;
	}

	public String getRoomNumber() {
		return roomNumber;
	}

	public void setRoomNumber(String roomNumber) {
		this.roomNumber = roomNumber;
	}

	public RequestCategory getRequestCategory() {
		return requestCategory;
	}

	public GuestAction getGuestAction() {
		return guestAction;
	}

	public HotelExtra getOfferedExtra() {
		return offeredExtra;
	}

	public AiMode getAiMode() {
		return aiMode;
	}

	public void decide(RequestCategory category, GuestAction action, HotelExtra extra, AiMode mode) {
		this.requestCategory = category;
		this.guestAction = action;
		this.offeredExtra = extra;
		this.aiMode = mode;
	}

	public long getStayTotalCents() {
		return stayTotalCents;
	}

	public long getCityTaxCents() {
		return cityTaxCents;
	}

	public void costed(long stayTotalCents, long cityTaxCents) {
		this.stayTotalCents = stayTotalCents;
		this.cityTaxCents = cityTaxCents;
	}

	public long getDepositCents() {
		return depositCents;
	}

	public void setDepositCents(long depositCents) {
		this.depositCents = depositCents;
	}

	public long getCommissionCents() {
		return commissionCents;
	}

	public long getNetRevenueCents() {
		return netRevenueCents;
	}

	public void revenue(long commissionCents, long netRevenueCents) {
		this.commissionCents = commissionCents;
		this.netRevenueCents = netRevenueCents;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getFinishedAt() {
		return finishedAt;
	}

	public void setFinishedAt(Instant finishedAt) {
		this.finishedAt = finishedAt;
	}
}
