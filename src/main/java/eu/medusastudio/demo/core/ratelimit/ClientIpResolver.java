package eu.medusastudio.demo.core.ratelimit;

import java.util.Arrays;
import java.util.List;

import org.springframework.stereotype.Component;

import eu.medusastudio.demo.config.DemoProperties;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Finds the visitor's IP address.
 *
 * Behind a proxy (Render, Cloudflare...) every request seems to come from the proxy, which writes the real
 * address into the X-Forwarded-For header: "client, proxy1, proxy2". A visitor can send that header too, with
 * any address in it, so we never trust its first entry. With N trusted proxies we take the N-th entry from the
 * end: the one the outermost trusted proxy saw. With 0 (running locally) we ignore the header.
 */
@Component
public class ClientIpResolver {

	private final int trustedProxyHops;

	public ClientIpResolver(DemoProperties props) {
		this.trustedProxyHops = props.trustedProxyHops();
	}

	public String resolve(HttpServletRequest request) {
		String header = request.getHeader("X-Forwarded-For");
		if (trustedProxyHops <= 0 || header == null || header.isBlank()) {
			return request.getRemoteAddr();
		}
		List<String> hops = Arrays.stream(header.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
		if (hops.size() < trustedProxyHops) {
			return request.getRemoteAddr();
		}
		return hops.get(hops.size() - trustedProxyHops);
	}
}
