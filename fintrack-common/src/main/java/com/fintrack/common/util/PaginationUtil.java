package com.fintrack.common.util;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public class PaginationUtil {

    public static final int DEFAULT_PAGE_SIZE = 20;

    public static Pageable createPageable(Integer page, Integer size, String sort, String direction) {
        int pageNumber = (page != null && page >= 0) ? page : 0;
        int pageSize = (size != null && size > 0) ? size : DEFAULT_PAGE_SIZE;

        if (sort != null && !sort.isBlank()) {
            Sort.Direction sortDirection = "desc".equalsIgnoreCase(direction) ? Sort.Direction.DESC
                    : Sort.Direction.ASC;
            return PageRequest.of(pageNumber, pageSize, Sort.by(sortDirection, sort));
        }

        return PageRequest.of(pageNumber, pageSize);
    }
}
