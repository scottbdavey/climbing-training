package com.climbtraining.plan;

import java.math.BigDecimal;

public enum LoadType {

	BODYWEIGHT, ADDED_KG, ASSISTED_KG, PERCENT_BODYWEIGHT, PERCENT_MAX, RPE;

	/**
	 * Whether {@code value} fits a load of {@code type}: required for every type except BODYWEIGHT (and no
	 * type), RPE within 1–10 and percentages at most 300.
	 */
	public static boolean isConsistent(LoadType type, BigDecimal value) {
		if (type == null || type == BODYWEIGHT) {
			return value == null;
		}
		if (value == null) {
			return false;
		}
		return switch (type) {
			case RPE -> value.compareTo(BigDecimal.ONE) >= 0 && value.compareTo(BigDecimal.TEN) <= 0;
			case PERCENT_BODYWEIGHT, PERCENT_MAX -> value.compareTo(BigDecimal.valueOf(300)) <= 0;
			default -> true;
		};
	}

}
