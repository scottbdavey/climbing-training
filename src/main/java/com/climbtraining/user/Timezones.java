package com.climbtraining.user;

import com.climbtraining.common.error.ApiException;
import java.time.ZoneId;
import org.springframework.http.HttpStatus;

public final class Timezones {

	private Timezones() {
	}

	/** Accepts IANA region IDs only (e.g. {@code Europe/London}); fixed offsets are rejected. */
	public static String requireValid(String timezone) {
		if (timezone == null || !ZoneId.getAvailableZoneIds().contains(timezone)) {
			throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "invalid-timezone",
					"Timezone must be an IANA zone ID such as Europe/London.");
		}
		return timezone;
	}

}
