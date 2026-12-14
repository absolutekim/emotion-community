package com.kimbo.emotion_community_api.support;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public final class DiaryLocalDates {

	private DiaryLocalDates() {
	}

	public static Instant startOfMonthInclusive(int year, int month, ZoneId zone) {
		return LocalDate.of(year, month, 1).atStartOfDay(zone).toInstant();
	}

	public static Instant startOfNextMonthExclusive(int year, int month, ZoneId zone) {
		return LocalDate.of(year, month, 1).plusMonths(1).atStartOfDay(zone).toInstant();
	}

	public static LocalDate toLocalDate(Instant instant, ZoneId zone) {
		return instant.atZone(zone).toLocalDate();
	}

	public static Instant startOfDayInclusive(LocalDate date, ZoneId zone) {
		return date.atStartOfDay(zone).toInstant();
	}

	public static Instant startOfNextDayExclusive(LocalDate date, ZoneId zone) {
		return date.plusDays(1).atStartOfDay(zone).toInstant();
	}
}