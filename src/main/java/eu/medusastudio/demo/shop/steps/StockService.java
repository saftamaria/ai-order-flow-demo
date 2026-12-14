package eu.medusastudio.demo.shop.steps;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import eu.medusastudio.demo.shop.model.Product;
import eu.medusastudio.demo.shop.repository.ProductRepository;

/** Steps 4 and 7: read the stock, then take the items off the shelf. */
@Service
public class StockService {

	public record StockCheck(int inStock, int requested, boolean enough, int lowStockThreshold) {
	}

	public record Reservation(int before, int after, int reserved, int backordered, boolean restockAlert) {
	}

	private final ProductRepository products;

	public StockService(ProductRepository products) {
		this.products = products;
	}

	/** Step 4: SELECT quantity FROM stock WHERE id = ?. Nothing changes yet. */
	@Transactional(readOnly = true)
	public StockCheck check(String productId, int requested) {
		Product p = products.findById(productId).orElseThrow();
		return new StockCheck(p.getQuantity(), requested, p.getQuantity() >= requested, p.getLowStockThreshold());
	}

	/**
	 * Step 7: takes as many items as the order may have (up to {@code wanted}). @Transactional: the UPDATE and
	 * the reads around it run as one unit; if anything fails, nothing is changed.
	 */
	@Transactional
	public Reservation reserve(String productId, int wanted) {
		for (int attempt = 0; attempt < 3; attempt++) {
			Product p = products.findById(productId).orElseThrow();
			int before = p.getQuantity();
			int n = Math.min(wanted, before);
			if (n == 0 || products.take(productId, n) == 1) {
				int after = before - n;
				return new Reservation(before, after, n, wanted - n, after < p.getLowStockThreshold());
			}
			// Somebody else took items between our read and our UPDATE: read again and retry.
		}
		Product p = products.findById(productId).orElseThrow();
		return new Reservation(p.getQuantity(), p.getQuantity(), 0, wanted, p.getQuantity() < p.getLowStockThreshold());
	}
}
