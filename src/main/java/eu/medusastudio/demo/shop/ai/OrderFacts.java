package eu.medusastudio.demo.shop.ai;

/**
 * Everything the model is told about an order. Only product ids and numbers: the customer's name never leaves
 * the server, so there is nothing personal in the request and no free text a visitor could use to steer the model.
 */
public record OrderFacts(String productId, String productName, int quantity, int inStock, int lowStockThreshold,
		String otherProductId) {

	public String cacheKey() {
		return productId + "|" + quantity + "|" + inStock;
	}
}
