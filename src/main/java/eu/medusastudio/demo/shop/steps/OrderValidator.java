package eu.medusastudio.demo.shop.steps;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.shop.model.Product;
import eu.medusastudio.demo.shop.repository.ProductRepository;
import eu.medusastudio.demo.shop.web.OrderRequest;

/**
 * Step 2. The simple checks (quantity 1-10, a name) are annotations on OrderRequest and run before the
 * controller. Here come the checks that need the database: does the product exist?
 */
@Component
public class OrderValidator {

	private final ProductRepository products;

	public OrderValidator(ProductRepository products) {
		this.products = products;
	}

	public Product validate(OrderRequest request) {
		return products.findById(request.productId())
				.orElseThrow(() -> new InvalidOrderException("productId", "This product does not exist in the demo shop."));
	}
}
