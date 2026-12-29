package com.climbtraining.common.error;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * A business error rendered as RFC 7807 Problem Details. {@code type} is a short kebab-case slug
 * (e.g. {@code invalid-credentials}) that clients can switch on.
 */
public class ApiException extends RuntimeException {

	private final HttpStatus status;

	private final String type;

	private final Map<String, Object> properties;

	public ApiException(HttpStatus status, String type, String detail) {
		this(status, type, detail, Map.of());
	}

	/** {@code properties} become extra members of the problem document (RFC 7807 extensions). */
	public ApiException(HttpStatus status, String type, String detail, Map<String, Object> properties) {
		super(detail);
		this.status = status;
		this.type = type;
		this.properties = properties;
	}

	public Map<String, Object> getProperties() {
		return properties;
	}

	public HttpStatus getStatus() {
		return status;
	}

	public String getType() {
		return type;
	}

}
