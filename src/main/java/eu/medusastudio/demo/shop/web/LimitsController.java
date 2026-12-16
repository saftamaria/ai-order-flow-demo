package eu.medusastudio.demo.shop.web;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import eu.medusastudio.demo.config.DemoProperties;
import eu.medusastudio.demo.core.ratelimit.ClientIpResolver;
import eu.medusastudio.demo.core.ratelimit.DemoKind;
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

	/** Tries left for this visitor on one demo: ?demo=shop (the default), logistics or hotel. */
	@GetMapping("/api/limits/me")
	public Limits me(@RequestParam(defaultValue = "shop") String demo, HttpServletRequest request) {
		DemoKind kind = DemoKind.fromKey(demo).orElse(DemoKind.SHOP);
		return new Limits(limiter.remaining(limiter.fingerprint(ipResolver.resolve(request)), kind), props.perIpLimit(),
				props.window().toHours());
	}
}
