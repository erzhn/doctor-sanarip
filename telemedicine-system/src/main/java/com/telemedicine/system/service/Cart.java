package com.telemedicine.system.service;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;

/** Корзина аптеки. Живёт в сессии пациента, в базу попадает только оформленный заказ. */
@Component
@SessionScope
public class Cart implements Serializable {

    public static final int MAX_QUANTITY = 20;

    private final Map<Long, Integer> quantities = new LinkedHashMap<>();

    public synchronized void add(Long medicineId) {
        quantities.merge(medicineId, 1, (a, b) -> Math.min(MAX_QUANTITY, a + b));
    }

    public synchronized void set(Long medicineId, int quantity) {
        if (quantity <= 0) {
            quantities.remove(medicineId);
        } else {
            quantities.put(medicineId, Math.min(MAX_QUANTITY, quantity));
        }
    }

    public synchronized void clear() {
        quantities.clear();
    }

    public synchronized Map<Long, Integer> getQuantities() {
        return new LinkedHashMap<>(quantities);
    }

    public synchronized int getCount() {
        return quantities.values().stream().mapToInt(Integer::intValue).sum();
    }
}
