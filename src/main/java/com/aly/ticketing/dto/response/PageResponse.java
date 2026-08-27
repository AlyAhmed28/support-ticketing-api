package com.aly.ticketing.dto.response;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/**
 * A stable pagination envelope.
 *
 * <p>Spring's own {@code Page} serialises with an unstable internal shape (it emits a
 * {@code pageable} object and, in recent versions, logs a warning about exactly this).
 * Mapping to our own record fixes the JSON contract so a client is not broken by a
 * Spring upgrade.
 *
 * @param <T> the element type of the page content
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {

    /**
     * Converts a {@code Page<E>} of entities into a {@code PageResponse<T>} of DTOs.
     *
     * @param page   the page returned by the repository
     * @param mapper how to turn one entity into one DTO, e.g. {@code TicketSummaryResponse::from}
     */
    public static <E, T> PageResponse<T> from(Page<E> page, Function<E, T> mapper) {
        return new PageResponse<>(
                page.getContent().stream().map(mapper).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast()
        );
    }
}
