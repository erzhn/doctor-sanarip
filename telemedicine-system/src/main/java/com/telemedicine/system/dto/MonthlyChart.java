package com.telemedicine.system.dto;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Столбчатый график числа консультаций за последние полгода: координаты для SVG 360 на 150. */
public record MonthlyChart(List<Bar> bars, long total) {

    private static final int MONTHS = 6;
    private static final int COLUMN = 60;
    private static final int WIDTH = 24;
    private static final int BASELINE = 120;
    private static final int MAX_HEIGHT = 92;

    public record Bar(String label, long count, int center, int labelY, String path) {
    }

    public static MonthlyChart of(Collection<LocalDateTime> dates) {
        Map<YearMonth, Long> counts = dates.stream().collect(Collectors.groupingBy(YearMonth::from, Collectors.counting()));
        YearMonth first = YearMonth.now().minusMonths(MONTHS - 1);
        long max = 1;
        long total = 0;
        for (int i = 0; i < MONTHS; i++) {
            long count = counts.getOrDefault(first.plusMonths(i), 0L);
            max = Math.max(max, count);
            total += count;
        }
        List<Bar> bars = new ArrayList<>();
        for (int i = 0; i < MONTHS; i++) {
            YearMonth month = first.plusMonths(i);
            long count = counts.getOrDefault(month, 0L);
            int height = count == 0 ? 0 : Math.max(6, (int) (MAX_HEIGHT * count / max));
            int center = i * COLUMN + COLUMN / 2;
            String label = month.getMonth().getDisplayName(TextStyle.SHORT_STANDALONE, Locale.forLanguageTag("ru"));
            bars.add(new Bar(label, count, center, BASELINE - height - 6, path(center - WIDTH / 2, height)));
        }
        return new MonthlyChart(bars, total);
    }

    /** Столбик со скруглённым верхом и прямым основанием. */
    private static String path(int x, int height) {
        if (height == 0) {
            return "";
        }
        int top = BASELINE - height;
        return "M%d %d V%d Q%d %d %d %d H%d Q%d %d %d %d V%d Z".formatted(
                x, BASELINE, top + 4, x, top, x + 4, top, x + WIDTH - 4, x + WIDTH, top, x + WIDTH, top + 4, BASELINE);
    }
}
