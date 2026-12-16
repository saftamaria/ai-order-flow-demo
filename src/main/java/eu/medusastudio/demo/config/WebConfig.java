package eu.medusastudio.demo.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;

import eu.medusastudio.demo.core.ratelimit.DemoKind;
import eu.medusastudio.demo.core.ratelimit.LimitInterceptor;

/** CORS (which websites may call the API) and the try-limit check in front of new orders. */
@Configuration
public class WebConfig implements WebMvcConfigurer {

	private final DemoProperties props;
	private final LimitInterceptor limitInterceptor;

	public WebConfig(DemoProperties props, LimitInterceptor limitInterceptor) {
		this.props = props;
		this.limitInterceptor = limitInterceptor;
	}

	@Override
	public void addCorsMappings(CorsRegistry registry) {
		registry.addMapping("/api/**")
				// Blank entries (an unset ${RENDER_EXTERNAL_URL:} locally) are dropped.
				.allowedOrigins(props.allowedOrigins().stream().map(String::trim).filter(o -> !o.isEmpty())
						.toArray(String[]::new))
				.allowedMethods("GET", "POST")
				.maxAge(3600);
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(limitInterceptor)
				.addPathPatterns(Arrays.stream(DemoKind.values()).map(DemoKind::createPath).toArray(String[]::new));
	}

	/** The shop is the page at /, the other demos have their own folder: /logistics/ and /hotel/. */
	@Override
	public void addViewControllers(ViewControllerRegistry registry) {
		for (String demo : new String[] { "logistics", "hotel" }) {
			registry.addRedirectViewController("/" + demo, "/" + demo + "/");
			registry.addViewController("/" + demo + "/").setViewName("forward:/" + demo + "/index.html");
		}
	}
}
