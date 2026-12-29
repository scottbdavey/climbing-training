package com.climbtraining.exercise;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import org.junit.jupiter.api.Test;

class ExerciseUnitTests {

	@Test
	void slugsAreLowerCaseAsciiWords() {
		assertThat(ExerciseService.slugify("Max hangs (20 mm)")).isEqualTo("max-hangs-20-mm");
		assertThat(ExerciseService.slugify("  Élan—Traverse!! ")).isEqualTo("elan-traverse");
		assertThat(ExerciseService.slugify("???")).isEqualTo("exercise");
		assertThat(ExerciseService.slugify("a".repeat(150))).hasSize(100);
	}

	@Test
	void videoProviderIsDetectedFromHost() {
		assertThat(VideoProvider.detect(URI.create("https://www.youtube.com/watch?v=x"))).isEqualTo(VideoProvider.YOUTUBE);
		assertThat(VideoProvider.detect(URI.create("https://youtu.be/x"))).isEqualTo(VideoProvider.YOUTUBE);
		assertThat(VideoProvider.detect(URI.create("https://player.vimeo.com/video/1"))).isEqualTo(VideoProvider.VIMEO);
		assertThat(VideoProvider.detect(URI.create("https://www.instagram.com/p/x"))).isEqualTo(VideoProvider.INSTAGRAM);
		// Look-alike domains are not trusted.
		assertThat(VideoProvider.detect(URI.create("https://notyoutube.com/x"))).isEqualTo(VideoProvider.OTHER);
	}

}
