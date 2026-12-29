package com.climbtraining.exercise;

import java.net.URI;
import java.util.Locale;

public enum VideoProvider {

	YOUTUBE, VIMEO, INSTAGRAM, OTHER;

	/** Detects the provider from the URL host (SPEC §4.8); unknown hosts are {@code OTHER}. */
	public static VideoProvider detect(URI uri) {
		String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
		if (matches(host, "youtube.com") || matches(host, "youtu.be")) {
			return YOUTUBE;
		}
		if (matches(host, "vimeo.com")) {
			return VIMEO;
		}
		if (matches(host, "instagram.com")) {
			return INSTAGRAM;
		}
		return OTHER;
	}

	private static boolean matches(String host, String domain) {
		return host.equals(domain) || host.endsWith("." + domain);
	}

}
