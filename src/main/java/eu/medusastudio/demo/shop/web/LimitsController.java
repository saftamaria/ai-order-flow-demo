package eu.medusastudio.demo.shop.web;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import eu.medusastudio.demo.config.DemoProperties;
import eu.medusastudio.demo.core.ratelimit.ClientIpResolver;
import eu.medusastudio.demo.core.ratelimit.TryLimiter;

@RestController
public class LimitsController {

	public record Limits(int remaining, int max, long windowHours) {
	}

	private final TryLimiter limiter;
	private final ClientIpResolver ipResolver;
	private final DemoProperties props;

	public LimitsController(TryLimiter limiter, ClientIpResolver ipResolver, DemoProperties props) {
		this.limiter = limiter;
		this.ipResolver = ipResolver;
		this.props = props;
	}

	@GetMapping("/api/limits/me")
	public Limits me(HttpServletRequest request) {
		return new Limits(limiter.remaining(limiter.fingerprint(ipResolver.resolve(request))), props.perIpLimit(),
				props.window().toHours());
	}
}
