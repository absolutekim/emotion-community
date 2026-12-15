package com.kimbo.emotion_community_api.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

public final class MutableTestClock extends Clock {

	private volatile Instant instant;
	private final ZoneId zone;

	public MutableTestClock(Instant initial, ZoneId zone) {
		this.instant = initial;
		this.zone = zone;
	}

	public void setInstant(Instant next) {
		this.instant = next;
	}

	public void advance(Duration duration) {
		instant = instant.plus(duration);
	}

	@Override
	public ZoneId getZone() {
		return zone;
	}

	@Override
	public Clock withZone(ZoneId zone) {
		return new MutableTestClock(instant, zone);
	}

	@Override
	public Instant instant() {
		return instant;
	}
}