package eu.medusastudio.demo.core.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import eu.medusastudio.demo.config.DemoProperties;

class ClientIpResolverTest {

	private static ClientIpResolver resolver(int hops) {
		return resolver(hops, "");
	}

	private static ClientIpResolver resolver(int hops, String header) {
		return new ClientIpResolver(new DemoProperties(List.of(), 2, Duration.ofHours(24), Duration.ZERO, hops, "", "", false, "", 0, header));
	}

	private static MockHttpServletRequest request(String remote, String xff) {
		MockHttpServletRequest r = new MockHttpServletRequest();
		r.setRemoteAddr(remote);
		if (xff != null) {
			r.addHeader("X-Forwarded-For", xff);
		}
		return r;
	}

	@Test
	void withoutProxiesTheHeaderIsIgnored() {
		assertThat(resolver(0).resolve(request("203.0.113.5", "1.2.3.4"))).isEqualTo("203.0.113.5");
	}

	@Test
	void behindOneProxyTheLastEntryIsTheVisitor() {
		assertThat(resolver(1).resolve(request("10.0.0.1", "203.0.113.5"))).isEqualTo("203.0.113.5");
	}

	@Test
	void aForgedFirstEntryIsNotTrusted() {
		// The visitor sent "X-Forwarded-For: 1.2.3.4" hoping for new tries; the proxy appended the real address.
		assertThat(resolver(1).resolve(request("10.0.0.1", "1.2.3.4, 203.0.113.5"))).isEqualTo("203.0.113.5");
	}

	@Test
	void aShortHeaderFallsBackToTheConnection() {
		assertThat(resolver(2).resolve(request("10.0.0.1", "203.0.113.5"))).isEqualTo("10.0.0.1");
	}

	@Test
	void theEdgeHeaderWinsWhenItIsSet() {
		// Render sits behind Cloudflare, which overwrites CF-Connecting-IP with the real visitor address.
		MockHttpServletRequest r = request("10.0.0.1", "1.2.3.4, 203.0.113.5, 10.1.2.3");
		r.addHeader("CF-Connecting-IP", "198.51.100.7");
		assertThat(resolver(1, "CF-Connecting-IP").resolve(r)).isEqualTo("198.51.100.7");
	}

	@Test
	void withoutTheEdgeHeaderTheForwardedChainIsUsed() {
		assertThat(resolver(1, "CF-Connecting-IP").resolve(request("10.0.0.1", "203.0.113.5"))).isEqualTo("203.0.113.5");
	}

	@Test
	void aMalformedEdgeHeaderIsIgnored() {
		MockHttpServletRequest r = request("10.0.0.1", "203.0.113.5");
		r.addHeader("CF-Connecting-IP", "hello, world");
		assertThat(resolver(1, "CF-Connecting-IP").resolve(r)).isEqualTo("203.0.113.5");
	}
}
