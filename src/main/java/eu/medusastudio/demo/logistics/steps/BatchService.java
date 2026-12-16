package eu.medusastudio.demo.logistics.steps;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import eu.medusastudio.demo.logistics.model.Batch;
import eu.medusastudio.demo.logistics.repository.BatchRepository;

/**
 * Step 4, and the restock in step 11. Skincare expires, so the warehouse ships FEFO: first expired, first out.
 * The batch that expires first leaves first, so nothing goes out of date on the shelf. One more rule: a parcel
 * going abroad must arrive with at least {@link #MIN_SHELF_LIFE_DAYS} days left, so a batch closer to its date
 * than that stays behind (in real life it goes to an outlet or a staff sale).
 */
@Service
public class BatchService {

	public static final int MIN_SHELF_LIFE_DAYS = 90;

	/** n jars taken from one batch. */
	public record Pick(String batch, LocalDate expiry, String location, int quantity) {
	}

	/** What step 4 did: the batches it looked at, in FEFO order, and what it took from them. */
	public record Reservation(List<Map<String, Object>> batches, List<Pick> picks, int reserved, int missing) {

		public boolean complete() {
			return missing == 0;
		}

		/** "BC-L2:4,BC-L3:1": stored with the shipment, so an unopened return knows where to go back. */
		public String encoded() {
			return String.join(",", picks.stream().map(p -> p.batch() + ":" + p.quantity()).toList());
		}
	}

	private final BatchRepository batches;
	private final Clock clock;

	public BatchService(BatchRepository batches, Clock clock) {
		this.batches = batches;
		this.clock = clock;
	}

	/**
	 * Takes {@code wanted} jars, oldest batch first. @Transactional: every UPDATE inside runs as one unit, so if
	 * there is not enough fresh stock, nothing is taken at all.
	 */
	@Transactional
	public Reservation reserveFefo(String productId, int wanted) {
		LocalDate cutoff = LocalDate.now(clock.withZone(ZoneOffset.UTC)).plusDays(MIN_SHELF_LIFE_DAYS);
		List<Batch> all = batches.findByProductIdOrderByExpiryAsc(productId);
		int fresh = all.stream().filter(b -> !b.getExpiry().isBefore(cutoff)).mapToInt(Batch::getQuantity).sum();

		List<Map<String, Object>> view = new ArrayList<>();
		List<Pick> picks = new ArrayList<>();
		int need = fresh >= wanted ? wanted : 0;
		for (Batch b : all) {
			Map<String, Object> row = new LinkedHashMap<>();
			row.put("batch", b.getCode());
			row.put("expiry", b.getExpiry().toString());
			row.put("location", b.getLocation());
			row.put("before", b.getQuantity());
			int taken = 0;
			if (b.getExpiry().isBefore(cutoff)) {
				row.put("skipped", "expires in less than " + MIN_SHELF_LIFE_DAYS + " days: not sent abroad");
			}
			else if (need > 0 && b.getQuantity() > 0) {
				int n = Math.min(need, b.getQuantity());
				// The guarded UPDATE: it only works if the jars are still there when it runs.
				if (batches.take(b.getCode(), n) == 1) {
					taken = n;
					need -= n;
					picks.add(new Pick(b.getCode(), b.getExpiry(), b.getLocation(), n));
				}
			}
			row.put("taken", taken);
			row.put("after", b.getQuantity() - taken);
			view.add(row);
		}
		if (fresh < wanted || need > 0) {
			// Not enough fresh jars (or another order took them a moment ago): roll back what this one took.
			picks.forEach(p -> batches.giveBack(p.batch(), p.quantity()));
			view.forEach(row -> {
				row.put("taken", 0);
				row.put("after", row.get("before"));
			});
			return new Reservation(view, List.of(), 0, wanted);
		}
		return new Reservation(view, picks, wanted, 0);
	}

	/** An unopened return goes back on the shelf, into the batches it came from. */
	@Transactional
	public int restock(String encodedPicks) {
		int back = 0;
		for (String part : encodedPicks == null || encodedPicks.isBlank() ? new String[0] : encodedPicks.split(",")) {
			String[] kv = part.split(":");
			int n = Integer.parseInt(kv[1]);
			back += batches.giveBack(kv[0], n) * n;
		}
		return back;
	}
}
