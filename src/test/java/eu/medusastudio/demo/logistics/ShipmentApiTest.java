package eu.medusastudio.demo.logistics;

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
class ShipmentApiTest {

	private static final String GOOD = """
			{ "productId": "barrier-cream", "quantity": 1, "destination": "DE", "postcode": "10115",
			  "customerName": "Jo Demo", "returnMessage": "The jar arrived cracked." }""";

	private static final String SLIDES = """
			{ "productId": "slide-pack", "quantity": 1, "customerName": "Jo Demo" }""";

	@Autowired
	MockMvc mvc;

	private static MockHttpServletRequestBuilder withIp(MockHttpServletRequestBuilder b, String ip) {
		return b.with(r -> {
			r.setRemoteAddr(ip);
			return r;
		});
	}

	private static MockHttpServletRequestBuilder ship(String ip, String json) {
		return withIp(post("/api/shipments").contentType(MediaType.APPLICATION_JSON).content(json), ip);
	}

	@Test
	void theCatalogHasProductsWithBatchesAndCountries() throws Exception {
		mvc.perform(get("/api/logistics/catalog")).andExpect(status().isOk())
				.andExpect(jsonPath("$.products", hasSize(3)))
				.andExpect(jsonPath("$.products[0].batches", hasSize(3)))
				.andExpect(jsonPath("$.destinations[0].code").value("UK"))
				.andExpect(jsonPath("$.destinations[0].currency").value("GBP"))
				.andExpect(jsonPath("$.minShelfLifeDays").value(90));
	}

	@Test
	void twoShipmentsThen429AndTheShopStillHasItsOwnTries() throws Exception {
		String ip = "198.51.100.10";
		mvc.perform(ship(ip, GOOD)).andExpect(status().isCreated())
				.andExpect(header().string("Location", startsWith("/api/shipments/SHIP-")))
				.andExpect(jsonPath("$.remaining").value(1));
		mvc.perform(ship(ip, GOOD)).andExpect(status().isCreated()).andExpect(jsonPath("$.remaining").value(0));
		mvc.perform(ship(ip, GOOD)).andExpect(status().isTooManyRequests())
				.andExpect(header().exists("Retry-After"))
				.andExpect(jsonPath("$.error").value("limit_reached"));
		mvc.perform(withIp(get("/api/limits/me").param("demo", "logistics"), ip)).andExpect(jsonPath("$.remaining").value(0));
		mvc.perform(withIp(get("/api/limits/me").param("demo", "shop"), ip)).andExpect(jsonPath("$.remaining").value(2));
		mvc.perform(withIp(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(SLIDES), ip))
				.andExpect(status().isCreated());
	}

	@Test
	void aWrongShipmentGets400AndCostsNoTry() throws Exception {
		String ip = "198.51.100.20";
		mvc.perform(ship(ip, GOOD.replace("10115", "SW1A 1AA"))).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("invalid_order"))
				.andExpect(jsonPath("$.fields.postcode").exists());
		mvc.perform(ship(ip, GOOD.replace("\"DE\"", "\"US\""))).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.destination").exists());
		mvc.perform(ship(ip, GOOD.replace("\"quantity\": 1", "\"quantity\": 6"))).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.quantity").exists());
		mvc.perform(ship(ip, GOOD.replace("barrier-cream", "eye-cream"))).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.productId").exists());
		mvc.perform(ship(ip, GOOD.replace("The jar arrived cracked.", ""))).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.returnMessage").exists());
		mvc.perform(ship(ip, GOOD.replace("The jar arrived cracked.", "x".repeat(281)))).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.returnMessage").exists());
		mvc.perform(ship(ip, "not json")).andExpect(status().isBadRequest());
		mvc.perform(withIp(get("/api/limits/me").param("demo", "logistics"), ip)).andExpect(jsonPath("$.remaining").value(2));
	}

	@Test
	void aUkPostcodeIsFineForTheUk() throws Exception {
		mvc.perform(ship("198.51.100.30", GOOD.replace("\"DE\"", "\"UK\"").replace("10115", "sw1a 1aa")))
				.andExpect(status().isCreated());
	}

	@Test
	void unknownShipmentIs404() throws Exception {
		mvc.perform(get("/api/shipments/SHIP-0")).andExpect(status().isNotFound());
		mvc.perform(get("/api/shipments/SHIP-0/events")).andExpect(status().isNotFound());
	}

	@Test
	void theDemoPageIsServed() throws Exception {
		mvc.perform(get("/logistics")).andExpect(status().is3xxRedirection());
		mvc.perform(get("/logistics/")).andExpect(status().isOk());
	}
}
