package eu.medusastudio.demo.shop.web;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import eu.medusastudio.demo.shop.repository.ProductRepository;

@RestController
@RequestMapping("/api")
public class CatalogController {

	public record ProductView(String id, String name, int priceCents, int inStock, int lowStockThreshold) {
	}

	private final ProductRepository products;

	public CatalogController(ProductRepository products) {
		this.products = products;
	}

	/** Also used to wake the server up: free hosting puts it to sleep after a quiet while. */
	@GetMapping("/health")
	public Map<String, String> health() {
		return Map.of("status", "ok");
	}

	@GetMapping("/products")
	public List<ProductView> products() {
		return products.findAll().stream()
				.map(p -> new ProductView(p.getId(), p.getName(), p.getPriceCents(), p.getQuantity(), p.getLowStockThreshold()))
				.toList();
	}
}
