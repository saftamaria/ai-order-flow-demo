package eu.medusastudio.demo.shop.ai;

import java.time.Duration;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.InternalServerException;
import com.anthropic.errors.OverloadedException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.StructuredMessage;
import com.anthropic.models.messages.StructuredMessageCreateParams;

import eu.medusastudio.demo.config.DemoProperties;
import eu.medusastudio.demo.core.ai.DecisionType;

/**
 * Step 5 with a real model: one Messages API call through the official Anthropic Java SDK.
 *
 * The credentials come from the environment (ANTHROPIC_API_KEY on the server), never from a file in this repo.
 */
@Component
public class ClaudeDecisionModel implements DecisionModel {

	private static final Logger log = LoggerFactory.getLogger(ClaudeDecisionModel.class);

	static final String SYSTEM_PROMPT = """
			You are the order-decision agent of a small demo web shop that sells a galaxy star projector night light \
			(id star-projector) and an extra slide pack with 24 new scenes for it (id slide-pack). You receive one order and its stock situation as JSON.

			Choose exactly one decision from allowedDecisions:
			- APPROVE: ship the order as it is.
			- SUGGEST_BUNDLE: ship the order and suggest the other product as a useful add-on (put its id in suggestion).
			- SPLIT_SHIPMENT: ship what is on the shelf now and the rest after the restock.
			- BACKORDER: accept the order and ship all of it after the restock.
			- MANUAL_REVIEW: a person checks the order before any payment is taken.

			Shop rules: 8 or more units of one product in an order is unusual for a household and may be a business \
			purchase, so it goes to MANUAL_REVIEW. The projector comes with a few slides; the slide pack adds 24 \
			new scenes, so a projector order that can ship in full is a good moment to suggest the slide pack. When only part of an order is on the shelf, prefer \
			shipping that part now.

			Write the reason for the customer: one or two short sentences in plain English, at most 220 characters, \
			no greeting, no promises about dates.""";

	private final DemoProperties props;
	private volatile AnthropicClient client;

	public ClaudeDecisionModel(DemoProperties props) {
		this.props = props;
	}

	@Override
	public String name() {
		return props.aiModel();
	}

	@Override
	public ModelAnswer decide(OrderFacts f, Set<DecisionType> allowed) {
		String facts = """
				{"product": "%s", "productName": "%s", "quantity": %d, "inStock": %d, "lowStockThreshold": %d, \
				"otherProduct": "%s", "allowedDecisions": [%s]}""".formatted(f.productId(), f.productName(),
				f.quantity(), f.inStock(), f.lowStockThreshold(), f.otherProductId(),
				allowed.stream().map(d -> "\"" + d.name() + "\"").collect(Collectors.joining(", ")));

		StructuredMessageCreateParams<ModelAnswer> params = MessageCreateParams.builder()
				.model(props.aiModel())
				.maxTokens(1024L)
				.system(SYSTEM_PROMPT)
				.outputConfig(ModelAnswer.class)
				.addUserMessage(facts)
				.build();
		try {
			StructuredMessage<ModelAnswer> response = client().messages().create(params);
			if (response.stopReason().filter(StopReason.REFUSAL::equals).isPresent()) {
				throw new ModelUnavailableException("the model declined to answer");
			}
			return response.content().stream()
					.flatMap(block -> block.text().stream())
					.map(text -> text.text())
					.findFirst()
					.orElseThrow(() -> new ModelUnavailableException("the answer had no JSON"));
		}
		// Most specific first, so the log says what really happened. The SDK already retried once.
		catch (RateLimitException e) {
			throw unavailable("rate limited", e);
		}
		catch (OverloadedException e) {
			throw unavailable("overloaded", e);
		}
		catch (InternalServerException e) {
			throw unavailable("server error " + e.statusCode(), e);
		}
		catch (AnthropicServiceException e) {
			throw unavailable("API error " + e.statusCode(), e);
		}
		catch (AnthropicIoException e) {
			throw unavailable("no connection or timeout", e);
		}
	}

	private ModelUnavailableException unavailable(String what, RuntimeException e) {
		log.warn("AI step: {} ({})", what, e.getMessage());
		return new ModelUnavailableException(what, e);
	}

	private AnthropicClient client() {
		AnthropicClient c = client;
		if (c == null) {
			synchronized (this) {
				if (client == null) {
					try {
						client = AnthropicOkHttpClient.builder()
								.fromEnv()
								.timeout(Duration.ofSeconds(20))
								.maxRetries(1)
								.build();
					}
					catch (RuntimeException e) {
						throw unavailable("no Anthropic credentials", e);
					}
				}
				c = client;
			}
		}
		return c;
	}
}
