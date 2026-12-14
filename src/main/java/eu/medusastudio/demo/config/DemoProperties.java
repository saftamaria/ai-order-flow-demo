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
 * @param trustedProxyHops proxies in front of the app that add themselves to X-Forwarded-For (0 locally, 3 on Render)
 * @param ipHashSecret     secret key for the IP fingerprint; empty = a random key for this run
 * @param adminKey         key for /api/admin/stats; empty = the endpoint is switched off
 * @param aiEnabled        true = step 5 asks a Claude model; false = fixed rules only (no cost)
 * @param aiModel          the model id, e.g. claude-haiku-5-5
 * @param aiDailyCap       real model calls allowed per day (UTC) for the whole demo; above it, fixed rules
 * @param clientIpHeader   header set by the edge proxy with the visitor's address (CF-Connecting-IP on Render);
 *                         empty = use X-Forwarded-For and {@code trustedProxyHops}
 */
@ConfigurationProperties(prefix = "demo")
public record DemoProperties(
		List<String> allowedOrigins,
		int perIpLimit,
		Duration window,
		Duration stepDelay,
		int trustedProxyHops,
		String ipHashSecret,
		String adminKey,
		boolean aiEnabled,
		String aiModel,
		int aiDailyCap,
		String clientIpHeader) {
}
