package eu.medusastudio.demo.shop.web;

public class OrderNotFoundException extends RuntimeException {

	public OrderNotFoundException(String id) {
		super("There is no demo order " + id + ". Orders are deleted after 24 hours.");
	}
}
