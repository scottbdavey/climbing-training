package com.climbtraining.common.error;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * Optimistic concurrency for clients (SPEC §7.6): a write may say which version it was based on, and is
 * refused with {@code 409 stale-version} (and the {@code currentVersion}) when someone changed it since.
 */
public final class StaleVersion {

	private StaleVersion() {
	}

	/** No-op when the client didn't send a version. */
	public static void check(Integer expected, int current) {
		if (expected != null && expected != current) {
			throw new ApiException(HttpStatus.CONFLICT, "stale-version",
					"This was changed by someone else since you loaded it; reload and retry.",
					Map.of("currentVersion", current));
		}
	}

}
