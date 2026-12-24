package com.telemedicine.system.controller.api;

import com.telemedicine.system.dto.ApiModels.DoctorResponse;
import com.telemedicine.system.dto.ApiModels.SlotResponse;
import com.telemedicine.system.service.DoctorService;
import com.telemedicine.system.service.SlotService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/doctors")
@RequiredArgsConstructor
@Tag(name = "Врачи")
public class DoctorApiController {

    private final DoctorService doctorService;
    private final SlotService slotService;

    @GetMapping
    @Operation(summary = "Поиск врачей", description = "sort: rating, price или по ФИО")
    public List<DoctorResponse> search(@RequestParam(required = false) String q,
                                       @RequestParam(required = false) Long specialtyId,
                                       @RequestParam(required = false) BigDecimal minRating,
                                       @RequestParam(required = false) String sort) {
        return doctorService.search(q, specialtyId, minRating, sort).stream().map(DoctorResponse::of).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Профиль врача")
    public DoctorResponse get(@PathVariable Long id) {
        return DoctorResponse.of(doctorService.getAvailable(id));
    }

    @GetMapping("/{id}/slots")
    @Operation(summary = "Свободное время врача")
    public List<SlotResponse> slots(@PathVariable Long id) {
        doctorService.getAvailable(id);
        return slotService.findFreeByDate(id).values().stream().flatMap(List::stream).map(SlotResponse::of).toList();
    }
}
