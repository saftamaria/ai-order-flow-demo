package eu.medusastudio.demo.hotel;

import eu.medusastudio.demo.core.pipeline.PipelineStep;

/** The 11 steps of a hotel booking, in order. Each has its own class, so you can study them one at a time. */
public enum HotelStep implements PipelineStep {

	RECEIVED(1, "Booking received", "BookingController.create()"),
	VALIDATED(2, "Validated", "BookingValidator.validate()"),
	SAVED(3, "Saved", "BookingRepository.save()"),
	ROOM_BLOCKED(4, "Room blocked on every channel", "AvailabilityService.block()"),
	SUPPLIES_RESERVED(5, "Supplies set aside", "SupplyService.reserve()"),
	STAY_COSTED(6, "Stay costed", "StayPricer.price()"),
	AI_GUEST_REQUEST(7, "AI reads the special request", "GuestRequestAgent.read()"),
	DEPOSIT(8, "Deposit and confirmation", "DepositSimulator.take()"),
	HOUSEKEEPING(9, "Housekeeping planned", "HousekeepingPlanner.plan()"),
	CHECK_OUT(10, "Check-out settled", "CheckoutSimulator.settle()"),
	COMPLETED(11, "Revenue by channel", "BookingPipeline.finish()");

	private final int number;
	private final String title;
	private final String javaClass;

	HotelStep(int number, String title, String javaClass) {
		this.number = number;
		this.title = title;
		this.javaClass = javaClass;
	}

	@Override
	public int number() {
		return number;
	}

	@Override
	public String title() {
		return title;
	}

	@Override
	public String javaClass() {
		return javaClass;
	}
}
