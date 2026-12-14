package eu.medusastudio.demo.shop.steps;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import eu.medusastudio.demo.shop.model.Product;

/** Step 8: the picking list a warehouse worker (or robot) follows, and the box size. */
@Service
public class FulfilmentService {

	public Map<String, Object> pickList(Product product, int reserved) {
		List<Map<String, Object>> lines = new ArrayList<>();
		lines.add(Map.of("shelf", product.getShelf(), "product", product.getName(), "quantity", reserved));
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("pickList", lines);
		data.put("box", reserved <= 2 ? "S" : reserved <= 5 ? "M" : "L");
		return data;
	}
}
