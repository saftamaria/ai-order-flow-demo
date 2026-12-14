package eu.medusastudio.demo.core.pipeline;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Sends step events to the browser with Server-Sent Events (SSE): one long HTTP response that the server keeps
 * writing to, "event: step / data: {json}". Simpler than WebSockets, because the browser only listens.
 *
 * The browser subscribes a moment after it placed the order, so every event is also kept, and a new
 * subscriber first gets the events it missed.
 */
@Component
public class EventHub {

	private static final Duration EMITTER_TIMEOUT = Duration.ofMinutes(2);

	private final Map<String, List<StepEvent>> history = new ConcurrentHashMap<>();
	private final Map<String, List<SseEmitter>> listeners = new ConcurrentHashMap<>();

	public void publish(StepEvent event) {
		List<StepEvent> past = history.computeIfAbsent(event.orderId(), id -> new CopyOnWriteArrayList<>());
		synchronized (past) {
			past.add(event);
			for (SseEmitter emitter : listeners.getOrDefault(event.orderId(), List.of())) {
				send(event.orderId(), emitter, event);
			}
		}
	}

	public SseEmitter subscribe(String orderId) {
		SseEmitter emitter = new SseEmitter(EMITTER_TIMEOUT.toMillis());
		List<StepEvent> past = history.computeIfAbsent(orderId, id -> new CopyOnWriteArrayList<>());
		synchronized (past) {
			for (StepEvent event : past) {
				if (!send(orderId, emitter, event)) {
					return emitter;
				}
			}
			if (!past.isEmpty() && past.get(past.size() - 1).isFinal()) {
				emitter.complete();
				return emitter;
			}
			listeners.computeIfAbsent(orderId, id -> new CopyOnWriteArrayList<>()).add(emitter);
		}
		Runnable remove = () -> listeners.getOrDefault(orderId, new ArrayList<>()).remove(emitter);
		emitter.onCompletion(remove);
		emitter.onTimeout(remove);
		emitter.onError(e -> remove.run());
		return emitter;
	}

	public List<StepEvent> eventsOf(String orderId) {
		return List.copyOf(history.getOrDefault(orderId, List.of()));
	}

	/** Forget the events of orders whose last event is older than {@code before}. */
	public void forgetBefore(Instant before) {
		history.entrySet().removeIf(e -> e.getValue().isEmpty()
				|| e.getValue().get(e.getValue().size() - 1).timestamp().isBefore(before));
		listeners.keySet().removeIf(id -> !history.containsKey(id));
	}

	private boolean send(String orderId, SseEmitter emitter, StepEvent event) {
		try {
			emitter.send(SseEmitter.event().name("step").id(orderId + "-" + event.step() + "-" + event.status())
					.data(event, MediaType.APPLICATION_JSON));
			if (event.isFinal()) {
				emitter.complete();
			}
			return true;
		}
		catch (IOException | IllegalStateException e) {
			listeners.getOrDefault(orderId, new ArrayList<>()).remove(emitter);
			return false;
		}
	}
}
