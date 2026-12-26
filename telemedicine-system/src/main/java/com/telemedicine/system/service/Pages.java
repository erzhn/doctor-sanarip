package com.telemedicine.system.service;

import java.util.function.Function;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/** Делит длинные списки на страницы. */
public final class Pages {

    public static final int SIZE = 20;

    private Pages() {
    }

    /** @param number номер страницы с единицы. Вместо несуществующей открывается ближайшая: список мог сократиться */
    static <T> Page<T> load(int number, Function<Pageable, Page<T>> query) {
        int index = Math.min(Math.max(number, 1), Integer.MAX_VALUE / SIZE) - 1;
        Page<T> page = query.apply(PageRequest.of(index, SIZE));
        if (page.isEmpty() && page.getTotalPages() > 0) {
            page = query.apply(PageRequest.of(page.getTotalPages() - 1, SIZE));
        }
        return page;
    }
}
