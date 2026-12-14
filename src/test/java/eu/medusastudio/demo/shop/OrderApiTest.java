package eu.medusastudio.demo.shop;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
class OrderApiTest {

	private static final String SPRAY = """
			{ "productId": "mosquito-spray", "quantity": 1, "customerName": "Jo Demo" }""";

	@Autowired
	MockMvc mvc;

	private static MockHttpServletRequestBuilder order(String ip, String json) {
		return post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(json).with(r -> {
			r.setRemoteAddr(ip);
			return r;
		});
	}

	@Test
	void productsAndHealth() throws Exception {
		mvc.perform(get("/api/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ok"));
		mvc.perform(get("/api/products")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
	}

	@Test
	void twoOrdersThen429() throws Exception {
		String ip = "192.0.2.10";
		mvc.perform(order(ip, SPRAY)).andExpect(status().isCreated())
				.andExpect(header().string("Location", startsWith("/api/orders/DEMO-")))
				.andExpect(jsonPath("$.remaining").value(1));
		mvc.perform(order(ip, SPRAY)).andExpect(status().isCreated()).andExpect(jsonPath("$.remaining").value(0));
		mvc.perform(order(ip, SPRAY)).andExpect(status().isTooManyRequests())
				.andExpect(header().exists("Retry-After"))
				.andExpect(jsonPath("$.error").value("limit_reached"));
		mvc.perform(get("/api/limits/me").with(r -> {
			r.setRemoteAddr(ip);
			return r;
		})).andExpect(jsonPath("$.remaining").value(0)).andExpect(jsonPath("$.max").value(2));
	}

	@Test
	void aWrongOrderGets400AndCostsNoTry() throws Exception {
		String ip = "192.0.2.20";
		mvc.perform(order(ip, """
				{ "productId": "mosquito-spray", "quantity": 11, "customerName": "Jo" }"""))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.quantity").exists());
		mvc.perform(order(ip, """
				{ "productId": "flamethrower", "quantity": 1, "customerName": "Jo" }"""))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.productId").exists());
		mvc.perform(order(ip, """
				{ "productId": "mosquito-spray", "quantity": 1, "customerName": "<script>" }"""))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.customerName").exists());
		mvc.perform(order(ip, "not json")).andExpect(status().isBadRequest());
		mvc.perform(get("/api/limits/me").with(r -> {
			r.setRemoteAddr(ip);
			return r;
		})).andExpect(jsonPath("$.remaining").value(2));
	}

	@Test
	void unknownOrderIs404() throws Exception {
		mvc.perform(get("/api/orders/DEMO-0")).andExpect(status().isNotFound());
		mvc.perform(get("/api/orders/DEMO-0/events")).andExpect(status().isNotFound());
	}

	@Test
	void adminNeedsTheKey() throws Exception {
		mvc.perform(get("/api/admin/stats")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/admin/stats").header("X-Admin-Key", "wrong")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/admin/stats").header("X-Admin-Key", "test-admin-key")).andExpect(status().isOk())
				.andExpect(jsonPath("$.aiCallsToday").value(0));
	}
}
