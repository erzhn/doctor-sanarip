package com.telemedicine.system.controller;

import com.telemedicine.system.dto.ChatMessageDto;
import com.telemedicine.system.exception.BusinessException;
import com.telemedicine.system.model.Appointment;
import com.telemedicine.system.security.UserPrincipal;
import com.telemedicine.system.service.ChatService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

/** Страница чата и её JSON-запросы. Доступ есть только у пациента и врача этой записи. */
@Controller
@RequestMapping("/chat/{appointmentId}")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @GetMapping
    public String page(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long appointmentId, Model model) {
        Appointment appointment = chatService.getChat(appointmentId, user.getId());
        boolean patient = appointment.getPatient().getId().equals(user.getId());
        model.addAttribute("appointment", appointment);
        model.addAttribute("companion", patient
                ? appointment.getDoctor().getUser().getFullName()
                : appointment.getPatient().getFullName());
        model.addAttribute("backUrl", patient
                ? "/patient/appointments/" + appointmentId
                : "/doctor/consultation/" + appointmentId);
        return "chat";
    }

    @ResponseBody
    @GetMapping("/messages")
    public List<ChatMessageDto> messages(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long appointmentId,
                                         @RequestParam(defaultValue = "0") Long after) {
        return chatService.read(appointmentId, user.getId(), after);
    }

    @ResponseBody
    @PostMapping("/messages")
    public ResponseEntity<Object> send(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long appointmentId,
                                       @RequestParam String text) {
        try {
            return ResponseEntity.ok(chatService.send(appointmentId, user.getId(), text));
        } catch (BusinessException e) {
            return ResponseEntity.badRequest().body(ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage()));
        }
    }
}
