package eu.medusastudio.demo.hotel.steps;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import eu.medusastudio.demo.hotel.catalog.HotelOption;
import eu.medusastudio.demo.hotel.catalog.RoomType;
import eu.medusastudio.demo.hotel.model.Supply;
import eu.medusastudio.demo.hotel.repository.SupplyRepository;

/**
 * Step 5: sets aside what the stay will use, night by night: towels, bed linen, toiletries and, with breakfast, a
 * place at the breakfast table each morning. The standards are written once here, so housekeeping and the kitchen
 * never have to guess.
 */
@Service
public class SupplyService {

	/** How much of one supply the stay needs, and the house standard that gives that number. */
	public record Need(String supplyId, int quantity, String standard) {
	}

	/** One supply set aside: before, after, and how many were missing if the store room ran short. */
	public record Line(String supply, String standard, int needed, int before, int after, int missing) {
	}

	/** A refill to ask for, because the store room went below its threshold. */
	public record Refill(String supply, int left, int threshold, String askWho, int askFor) {
	}

	public record Reservation(List<Line> lines, List<Refill> refills) {

		public boolean shortOfSomething() {
			return lines.stream().anyMatch(l -> l.missing() > 0);
		}
	}

	private final SupplyRepository supplies;

	public SupplyService(SupplyRepository supplies) {
		this.supplies = supplies;
	}

	/** The house standards, as numbers for this stay. */
	public static List<Need> plan(RoomType type, int guests, int nights, Set<HotelOption> options) {
		int everySecondNight = (nights + 1) / 2;
		List<Need> needs = new ArrayList<>();
		needs.add(new Need("towels", guests * 2 * everySecondNight, "2 per guest, fresh every 2nd night"));
		needs.add(new Need("linen", type.beds() * (1 + (nights - 1) / 3), "1 set per bed, changed every 3rd night"));
		needs.add(new Need("toiletries", guests * everySecondNight, "1 kit per guest, refilled every 2nd night"));
		if (options.contains(HotelOption.BREAKFAST)) {
			needs.add(new Need("breakfast", guests * nights, "1 place per guest, every morning"));
		}
		return needs;
	}

	/**
	 * Takes every need from the store room with the same guarded UPDATE as the rooms (WHERE quantity >= n). If a
	 * store room is short, what is there is taken and the rest is reported missing, to come with the next refill.
	 */
	@Transactional
	public Reservation reserve(List<Need> needs) {
		List<Line> lines = new ArrayList<>();
		List<Refill> refills = new ArrayList<>();
		for (Need need : needs) {
			Supply s = supplies.findById(need.supplyId()).orElseThrow();
			int before = s.getQuantity();
			int taken = need.quantity();
			if (supplies.take(s.getId(), taken) == 0) {
				taken = Math.min(need.quantity(), supplies.findById(s.getId()).orElseThrow().getQuantity());
				if (taken > 0 && supplies.take(s.getId(), taken) == 0) {
					taken = 0;
				}
			}
			int after = before - taken;
			lines.add(new Line(s.getName(), need.standard(), need.quantity(), before, after, need.quantity() - taken));
			if (after < s.getLowStockThreshold()) {
				refills.add(new Refill(s.getName(), after, s.getLowStockThreshold(), s.getRefilledBy(),
						s.getInitialQuantity() - after));
			}
		}
		return new Reservation(lines, refills);
	}
}
