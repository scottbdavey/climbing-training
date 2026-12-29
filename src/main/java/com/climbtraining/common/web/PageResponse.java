package com.climbtraining.common.web;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/** Paginated list envelope used by every list endpoint (SPEC §8). */
public record PageResponse<T>(List<T> items, int page, int size, long total) {

	public static <E, T> PageResponse<T> from(Page<E> page, Function<? super E, ? extends T> mapper) {
		return new PageResponse<>(page.getContent().stream().<T>map(mapper).toList(), page.getNumber(),
				page.getSize(), page.getTotalElements());
	}

}
