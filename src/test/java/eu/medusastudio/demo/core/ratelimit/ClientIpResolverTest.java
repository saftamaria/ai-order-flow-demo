package eu.medusastudio.demo.core.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import eu.medusastudio.demo.config.DemoProperties;

class ClientIpResolverTest {

	private static ClientIpResolver resolver(int hops) {
		return new ClientIpResolver(new DemoProperties(List.of(), 2, Duration.ofHours(24), Duration.ZERO, hops, "", "", false, "", 0));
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
}
