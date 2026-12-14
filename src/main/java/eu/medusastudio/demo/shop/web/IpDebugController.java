package eu.medusastudio.demo.shop.web;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import eu.medusastudio.demo.core.ratelimit.ClientIpResolver;
import jakarta.servlet.http.HttpServletRequest;

/**
 * TEMPORARY: shows the caller the address headers of their own request, to see what the host's proxies send.
 * Nothing is stored. Removed once the right header is known.
 */
@RestController
public class IpDebugController {

	private final ClientIpResolver resolver;

	public IpDebugController(ClientIpResolver resolver) {
		this.resolver = resolver;
	}

	@GetMapping("/api/debug/ip")
	public Map<String, String> ip(HttpServletRequest request) {
		Map<String, String> out = new LinkedHashMap<>();
		out.put("remoteAddr", request.getRemoteAddr());
		for (String h : new String[] { "X-Forwarded-For", "CF-Connecting-IP", "True-Client-IP", "X-Real-IP", "X-Forwarded-Proto" }) {
			out.put(h, String.valueOf(request.getHeader(h)));
		}
		out.put("resolved", resolver.resolve(request));
		return out;
	}
}
