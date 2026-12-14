package eu.medusastudio.demo.shop;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;

import eu.medusastudio.demo.MutableClock;
import eu.medusastudio.demo.config.DemoProperties;
import eu.medusastudio.demo.core.ai.AiDecision;
import eu.medusastudio.demo.core.ai.AiMode;
import eu.medusastudio.demo.core.ai.DecisionType;
import eu.medusastudio.demo.shop.ai.AiBudget;
import eu.medusastudio.demo.shop.ai.DecisionModel;
import eu.medusastudio.demo.shop.ai.ModelAnswer;
import eu.medusastudio.demo.shop.ai.ModelUnavailableException;
import eu.medusastudio.demo.shop.ai.OrderFacts;
import eu.medusastudio.demo.shop.steps.AiDecisionAgent;

/** Step 5 without calling any real model: a stand-in answers instead. */
class AiDecisionAgentTest {

	private static final OrderFacts THREE_PROJECTORS = new OrderFacts("star-projector", "Galaxy star projector", 3, 7, 3, "slide-pack");
	private static final OrderFacts EMPTY_SHELF = new OrderFacts("star-projector", "Galaxy star projector", 1, 0, 3, "slide-pack");

	private final MutableClock clock = new MutableClock();
	private final AtomicInteger calls = new AtomicInteger();

	private static DemoProperties props(boolean aiOn, int cap) {
		return new DemoProperties(List.of(), 2, Duration.ofHours(24), Duration.ZERO, 0, "", "", aiOn, "test-model", cap, "");
	}

	private AiDecisionAgent agent(boolean aiOn, int cap, Supplier<ModelAnswer> answer) {
		DemoProperties p = props(aiOn, cap);
		DecisionModel model = new DecisionModel() {
			@Override
			public ModelAnswer decide(OrderFacts facts, Set<DecisionType> allowed) {
				calls.incrementAndGet();
				return answer.get();
			}

			@Override
			public String name() {
				return "test-model";
			}
		};
		return new AiDecisionAgent(model, new AiBudget(p, clock), p);
	}

	private static Supplier<ModelAnswer> answers(DecisionType d, String reason) {
		return () -> new ModelAnswer(d, reason, "");
	}

	@Test
	void switchedOffMeansFixedRulesAndNoCall() {
		AiDecision d = agent(false, 50, answers(DecisionType.APPROVE, "ok")).decide(THREE_PROJECTORS);
		assertThat(d.mode()).isEqualTo(AiMode.SIMULATED);
		assertThat(d.decision()).isEqualTo(DecisionType.SUGGEST_BUNDLE);
		assertThat(d.note()).contains("switched off");
		assertThat(calls).hasValue(0);
	}

	@Test
	void aGoodAnswerIsUsedOnceAndThenReused() {
		AiDecisionAgent agent = agent(true, 50, answers(DecisionType.SUGGEST_BUNDLE, "The slides add new scenes."));
		AiDecision first = agent.decide(THREE_PROJECTORS);
		AiDecision second = agent.decide(THREE_PROJECTORS);

		assertThat(first.mode()).isEqualTo(AiMode.LIVE);
		assertThat(first.suggestion()).isEqualTo("slide-pack");
		assertThat(second.mode()).isEqualTo(AiMode.CACHED);
		assertThat(second.reason()).isEqualTo(first.reason());
		assertThat(calls).hasValue(1);
	}

	@Test
	void anAnswerThatBreaksTheRulesIsReplaced() {
		// The shelf is empty, so approving would sell something that does not exist.
		AiDecision d = agent(true, 50, answers(DecisionType.APPROVE, "Sure!")).decide(EMPTY_SHELF);
		assertThat(d.mode()).isEqualTo(AiMode.SIMULATED);
		assertThat(d.decision()).isEqualTo(DecisionType.BACKORDER);
		assertThat(d.note()).contains("broke a shop rule");
	}

	@Test
	void anUnavailableModelFallsBackToTheRules() {
		AiDecision d = agent(true, 50, () -> {
			throw new ModelUnavailableException("overloaded");
		}).decide(THREE_PROJECTORS);
		assertThat(d.mode()).isEqualTo(AiMode.SIMULATED);
		assertThat(d.note()).contains("overloaded");
	}

	@Test
	void theDailyBudgetStopsModelCallsUntilTomorrow() {
		AiDecisionAgent agent = agent(true, 2, answers(DecisionType.BACKORDER, "After the restock."));
		for (int stock = 0; stock < 2; stock++) {
			agent.decide(new OrderFacts("slide-pack", "Extra slide pack", 5, stock, 10, "star-projector"));
		}
		AiDecision third = agent.decide(new OrderFacts("slide-pack", "Extra slide pack", 5, 2, 10, "star-projector"));
		assertThat(third.mode()).isEqualTo(AiMode.SIMULATED);
		assertThat(third.note()).contains("budget");
		assertThat(calls).hasValue(2);

		clock.advance(Duration.ofDays(1));
		assertThat(agent.decide(new OrderFacts("slide-pack", "Extra slide pack", 5, 3, 10, "star-projector")).mode())
				.isEqualTo(AiMode.LIVE);
	}

	@Test
	void aLongReasonIsShortened() {
		AiDecision d = agent(true, 50, answers(DecisionType.APPROVE, "word ".repeat(100))).decide(THREE_PROJECTORS);
		assertThat(d.reason()).hasSizeLessThanOrEqualTo(281).endsWith("…");
	}
}
