package com.climbtraining.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.climbtraining.common.error.ApiException;
import org.junit.jupiter.api.Test;

class TimezonesTests {

	@Test
	void acceptsIanaZones() {
		assertThat(Timezones.requireValid("Europe/London")).isEqualTo("Europe/London");
	}

	@Test
	void rejectsOffsetsAndUnknownZones() {
		assertThatThrownBy(() -> Timezones.requireValid("+01:00")).isInstanceOf(ApiException.class);
		assertThatThrownBy(() -> Timezones.requireValid("Mars/Olympus")).isInstanceOf(ApiException.class);
		assertThatThrownBy(() -> Timezones.requireValid(null)).isInstanceOf(ApiException.class);
	}

}
