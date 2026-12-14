package eu.medusastudio.demo.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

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
				.allowedOrigins(props.allowedOrigins().toArray(String[]::new))
				.allowedMethods("GET", "POST")
				.maxAge(3600);
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(limitInterceptor).addPathPatterns("/api/orders");
	}
}
