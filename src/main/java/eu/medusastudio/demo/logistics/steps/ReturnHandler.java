package eu.medusastudio.demo.logistics.steps;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.core.pipeline.StepStatus;
import eu.medusastudio.demo.logistics.LocalMoney;
import eu.medusastudio.demo.logistics.ai.ReturnCategory;
import eu.medusastudio.demo.logistics.ai.ReturnVerdict;
import eu.medusastudio.demo.logistics.model.Shipment;
import eu.medusastudio.demo.logistics.model.ShipmentStatus;
import eu.medusastudio.demo.logistics.steps.BatchService.Reservation;

/**
 * Step 11: the code carries out what the agent decided. The agent only chose; the money, the stock and the
 * replacement parcel are handled here, by ordinary code with ordinary rules:
 * <ul>
 * <li>REFUND: the whole invoice goes back (simulated). Unopened jars go back into their batch; damaged ones are
 * written off.</li>
 * <li>EXCHANGE: new jars are reserved, oldest batch first, and a replacement parcel ships. Damaged jars are written
 * off; a parcel sent by mistake goes back to the 3PL.</li>
 * <li>REFUSE: nothing moves; the customer has the polite reply.</li>
 * <li>PERSON: nothing automatic happens; a ticket waits for a member of staff.</li>
 * </ul>
 */
@Component
public class ReturnHandler {

	public record Outcome(StepStatus status, ShipmentStatus shipmentStatus, String text, Map<String, Object> data) {
	}

	private final BatchService batches;
	private final CarrierSimulator carrier;

	public ReturnHandler(BatchService batches, CarrierSimulator carrier) {
		this.batches = batches;
		this.carrier = carrier;
	}

	/** @param unit what one item is called: "jar", "bottle", "tube" */
	public Outcome execute(Shipment s, ReturnVerdict v, String unit) {
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("decision", v.decision().name());
		String total = LocalMoney.format(s.getTotalMinor(), s.getCurrency());
		String jars = s.getQuantity() == 1 ? unit : unit + "s";
		switch (v.decision()) {
			case REFUND -> {
				s.setRefundedMinor(s.getTotalMinor());
				data.put("refund", total + " (simulated)");
				boolean resell = v.category() == ReturnCategory.CHANGED_MIND_UNOPENED || v.category() == ReturnCategory.LATE;
				String stock;
				if (resell) {
					int back = batches.restock(s.getPicks());
					data.put("restocked", back);
					data.put("restockSql", "UPDATE batches SET quantity = quantity + n WHERE code = ?");
					stock = "The " + back + " unopened " + (back == 1 ? unit + " goes" : unit + "s go") + " back into "
							+ batchList(s.getPicks()) + ".";
				}
				else {
					data.put("restocked", 0);
					data.put("writtenOff", s.getQuantity());
					stock = "The " + jars + " cannot be sold again, so they are written off, not put back on the shelf.";
				}
				return new Outcome(StepStatus.DONE, ShipmentStatus.COMPLETED,
						"Refund of " + total + " issued (simulated). " + stock, data);
			}
			case EXCHANGE -> {
				Reservation r = batches.reserveFefo(s.getProductId(), s.getQuantity());
				if (!r.complete()) {
					data.put("replacement", "no fresh stock left");
					return new Outcome(StepStatus.WARNING, ShipmentStatus.WITH_A_PERSON,
							"There is no fresh stock for the replacement right now, so a person arranges it.", data);
				}
				CarrierSimulator.Label label = carrier.ship(s.getDestination(), total);
				data.put("replacementFrom", r.encoded());
				data.put("replacementTracking", label.tracking());
				String first;
				if (v.category() == ReturnCategory.WRONG_ITEM) {
					first = " The parcel sent by mistake comes back to the 3PL to be checked and shelved.";
				}
				else {
					data.put("writtenOff", s.getQuantity());
					first = " The first " + jars + " are written off when they come back.";
				}
				return new Outcome(StepStatus.DONE, ShipmentStatus.COMPLETED,
						"A replacement of " + s.getQuantity() + " " + jars + " ships from " + batchList(r.encoded())
								+ ", tracking " + label.tracking() + "." + first,
						data);
			}
			case REFUSE -> {
				data.put("refund", "none");
				return new Outcome(StepStatus.DONE, ShipmentStatus.COMPLETED,
						"No refund: the policy does not take opened skincare back. The customer has the polite reply, and can still write to a person.",
						data);
			}
			default -> {
				data.put("ticket", "waiting for a member of staff");
				return new Outcome(StepStatus.WARNING, ShipmentStatus.WITH_A_PERSON,
						"A ticket is open for a person. Nothing was refunded, shipped or restocked automatically.", data);
			}
		}
	}

	/** "BC-L2:4,BC-L3:1" -> "batch BC-L2 and batch BC-L3". */
	static String batchList(String encoded) {
		String[] codes = encoded == null || encoded.isBlank() ? new String[0]
				: java.util.Arrays.stream(encoded.split(",")).map(p -> "batch " + p.split(":")[0]).toArray(String[]::new);
		return codes.length == 0 ? "stock" : String.join(" and ", codes);
	}
}
