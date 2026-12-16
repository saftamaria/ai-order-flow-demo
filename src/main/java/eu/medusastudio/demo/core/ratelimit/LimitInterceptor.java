package eu.medusastudio.demo.core.ratelimit;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import eu.medusastudio.demo.config.DemoProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Runs before a new run is started (POST /api/orders, /api/shipments or /api/bookings), even before the request body is read: a visitor with no tries left gets
 * HTTP 429 at once and nothing else is done. (The try itself is used later, once the order is valid,
 * so a typing mistake does not cost a try.)
 */
@Component
public class LimitInterceptor implements HandlerInterceptor {

	private final TryLimiter limiter;
	private final ClientIpResolver ipResolver;
	private final DemoProperties props;

	public LimitInterceptor(TryLimiter limiter, ClientIpResolver ipResolver, DemoProperties props) {
		this.limiter = limiter;
		this.ipResolver = ipResolver;
		this.props = props;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		if (!"POST".equals(request.getMethod())) {
			return true;
		}
		DemoKind demo = DemoKind.fromCreatePath(request.getRequestURI()).orElse(null);
		if (demo != null && limiter.remaining(limiter.fingerprint(ipResolver.resolve(request)), demo) <= 0) {
			throw new LimitReachedException(props.perIpLimit(), props.window());
		}
		return true;
	}
}
