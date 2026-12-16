package eu.medusastudio.demo.core.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import eu.medusastudio.demo.MutableClock;
import eu.medusastudio.demo.TestClockConfig;

@SpringBootTest
@Import(TestClockConfig.class)
class TryLimiterTest {

	@Autowired
	TryLimiter limiter;

	@Autowired
	MutableClock clock;

	@Test
	void theFingerprintIsStableAndHidesTheAddress() {
		String a = limiter.fingerprint("203.0.113.5");
		assertThat(a).isEqualTo(limiter.fingerprint("203.0.113.5")).doesNotContain("203.0.113.5").hasSize(64);
		assertThat(limiter.fingerprint("203.0.113.6")).isNotEqualTo(a);
	}

	@Test
	void twoTriesThenNoMoreUntilTheWindowPasses() {
		String me = limiter.fingerprint("198.51.100.1");
		String other = limiter.fingerprint("198.51.100.2");

		assertThat(limiter.consume(me, DemoKind.SHOP)).isEqualTo(1);
		assertThat(limiter.consume(me, DemoKind.SHOP)).isZero();
		assertThatThrownBy(() -> limiter.consume(me, DemoKind.SHOP)).isInstanceOf(LimitReachedException.class);
		assertThat(limiter.remaining(other, DemoKind.SHOP)).isEqualTo(2);
		// Each demo counts its own tries.
		assertThat(limiter.remaining(me, DemoKind.HOTEL)).isEqualTo(2);
		assertThat(limiter.remaining(me, DemoKind.LOGISTICS)).isEqualTo(2);

		clock.advance(Duration.ofHours(24).plusMinutes(1));
		assertThat(limiter.remaining(me, DemoKind.SHOP)).isEqualTo(2);
	}
}
