package eu.medusastudio.demo.config;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Everything you can tune without touching code, read from application.properties (prefix "demo").
 *
 * @param allowedOrigins   web pages that may call this API from a browser (CORS)
 * @param perIpLimit       demo orders allowed per visitor (IP address) inside {@code window}
 * @param window           how long a used try counts, and how long orders and IP fingerprints are kept
 * @param stepDelay        pause between two steps, so a person can follow them live
 * @param trustedProxyHops proxies in front of the app that add themselves to X-Forwarded-For (0 locally, 1 on Render)
 * @param ipHashSecret     secret key for the IP fingerprint; empty = a random key for this run
 * @param adminKey         key for /api/admin/stats; empty = the endpoint is switched off
 */
@ConfigurationProperties(prefix = "demo")
public record DemoProperties(
		List<String> allowedOrigins,
		int perIpLimit,
		Duration window,
		Duration stepDelay,
		int trustedProxyHops,
		String ipHashSecret,
		String adminKey) {
}
