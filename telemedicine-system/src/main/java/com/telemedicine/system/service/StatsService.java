package com.telemedicine.system.service;

import com.telemedicine.system.dto.AdminStats;
import com.telemedicine.system.dto.MonthlyChart;
import com.telemedicine.system.model.AppointmentStatus;
import com.telemedicine.system.model.OrderStatus;
import com.telemedicine.system.model.Role;
import com.telemedicine.system.repository.AppointmentRepository;
import com.telemedicine.system.repository.OrderRepository;
import com.telemedicine.system.repository.UserRepository;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StatsService {

    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final OrderRepository orderRepository;

    @Transactional(readOnly = true)
    public AdminStats collect() {
        Map<AppointmentStatus, Long> appointments = new LinkedHashMap<>();
        for (AppointmentStatus status : AppointmentStatus.values()) {
            appointments.put(status, appointmentRepository.countByStatus(status));
        }
        Map<OrderStatus, Long> orders = new LinkedHashMap<>();
        for (OrderStatus status : OrderStatus.values()) {
            orders.put(status, orderRepository.countByStatus(status));
        }
        YearMonth month = YearMonth.now();
        List<LocalDateTime> dates = appointmentRepository.findDatesBetween(
                month.minusMonths(5).atDay(1).atStartOfDay(), month.plusMonths(1).atDay(1).atStartOfDay());
        return new AdminStats(userRepository.countByRole(Role.PATIENT), userRepository.countByRole(Role.DOCTOR),
                appointments, orders, MonthlyChart.of(dates));
    }
}
