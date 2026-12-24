package com.telemedicine.system.dto;

import com.telemedicine.system.model.AppointmentStatus;
import com.telemedicine.system.model.OrderStatus;
import java.util.Map;

public record AdminStats(
        long patients,
        long doctors,
        Map<AppointmentStatus, Long> appointments,
        Map<OrderStatus, Long> orders,
        MonthlyChart chart) {
}
