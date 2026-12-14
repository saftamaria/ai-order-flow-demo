package eu.medusastudio.demo.core.ratelimit;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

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
 *
 * Some hosts add several proxies of their own, and which ones changes from request to request. There the edge
 * proxy's own header is the reliable one: Cloudflare (in front of Render) overwrites CF-Connecting-IP with the
 * address it saw, whatever the visitor sent. Name it in {@code demo.client-ip-header} and it wins.
 */
@Component
public class ClientIpResolver {

	/** Digits, dots, colons and hex letters only: an IPv4 or IPv6 address, nothing else. */
	private static final Pattern ADDRESS = Pattern.compile("[0-9A-Fa-f.:]{2,45}");

	private final int trustedProxyHops;
	private final String clientIpHeader;

	public ClientIpResolver(DemoProperties props) {
		this.trustedProxyHops = props.trustedProxyHops();
		this.clientIpHeader = props.clientIpHeader() == null ? "" : props.clientIpHeader().trim();
	}

	public String resolve(HttpServletRequest request) {
		if (!clientIpHeader.isEmpty()) {
			String edge = request.getHeader(clientIpHeader);
			if (edge != null && ADDRESS.matcher(edge.trim()).matches()) {
				return edge.trim();
			}
		}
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
