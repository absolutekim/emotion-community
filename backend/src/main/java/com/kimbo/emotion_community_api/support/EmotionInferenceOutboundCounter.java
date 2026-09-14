package com.kimbo.emotion_community_api.support;

import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Component;

@Component
public class EmotionInferenceOutboundCounter {

	private final AtomicLong count = new AtomicLong();

	public void increment() {
		count.incrementAndGet();
	}

	public long get() {
		return count.get();
	}

	public void reset() {
		count.set(0);
	}
}