package eu.medusastudio.demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * A fictional shop whose orders are processed step by step, so every step can be watched and explained.
 * Start here, then follow an order: shop/web/OrderController -> shop/OrderPipeline -> shop/steps/*.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class AiOrderFlowDemoApplication {

	public static void main(String[] args) {
		SpringApplication.run(AiOrderFlowDemoApplication.class, args);
	}

}
