package com.telemedicine.system.controller;

import com.telemedicine.system.model.*;
import com.telemedicine.system.service.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@Controller
@RequestMapping("/patient")
public class PatientController {

    @Autowired
    private DoctorService doctorService;

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private UserService userService;

    @Autowired
    private ReviewService reviewService;

    @Autowired
    private ChatService chatService;

    @Autowired
    private NotificationService notificationService;

    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication, Model model) {
        String username = authentication.getName();
        User patient = userService.findByUsername(username).orElseThrow();

        List<Appointment> appointments = appointmentService.findByPatientId(patient.getId());
        Long unreadNotifications = notificationService.getUnreadCount(patient.getId());

        model.addAttribute("appointments", appointments);
        model.addAttribute("patientName", patient.getFullName());
        model.addAttribute("unreadCount", unreadNotifications);
        model.addAttribute("totalAppointments", appointments.size());
        model.addAttribute("completedAppointments", appointments.stream()
                .filter(a -> a.getStatus() == AppointmentStatus.COMPLETED)
                .count());

        return "patient/dashboard";
    }

    @GetMapping("/doctors")
    public String listDoctors(
            @RequestParam(required = false) String specialty,
            @RequestParam(required = false) Double minRating,
            @RequestParam(required = false) String sortBy,
            Model model) {

        List<Doctor> doctors;
        if (specialty != null && !specialty.isEmpty()) {
            doctors = doctorService.searchBySpecialty(specialty);
        } else {
            doctors = doctorService.findAll();
        }

        if (minRating != null) {
            doctors = doctors.stream()
                    .filter(d -> d.getRating() != null && d.getRating() >= minRating)
                    .toList();
        }

        if ("rating".equals(sortBy)) {
            doctors = doctors.stream()
                    .sorted((d1, d2) -> {
                        Double r1 = d1.getRating() == null ? 0.0 : d1.getRating();
                        Double r2 = d2.getRating() == null ? 0.0 : d2.getRating();
                        return r2.compareTo(r1);
                    })
                    .toList();
        } else if ("price".equals(sortBy)) {
            doctors = doctors.stream()
                    .sorted((d1, d2) -> {
                        Double p1 = d1.getConsultationPrice() == null ? 0.0 : d1.getConsultationPrice();
                        Double p2 = d2.getConsultationPrice() == null ? 0.0 : d2.getConsultationPrice();
                        return p1.compareTo(p2);
                    })
                    .toList();
        }

        model.addAttribute("doctors", doctors);
        model.addAttribute("searchSpecialty", specialty);
        model.addAttribute("minRating", minRating);
        model.addAttribute("sortBy", sortBy);

        return "patient/doctors";
    }

    @GetMapping("/doctor/{id}")
    public String doctorProfile(@PathVariable Long id, Model model) {
        Doctor doctor = doctorService.findById(id).orElseThrow();
        List<Review> reviews = reviewService.findByDoctorId(id);

        model.addAttribute("doctor", doctor);
        model.addAttribute("reviews", reviews);

        return "patient/doctor-profile";
    }

    @GetMapping("/book-appointment/{doctorId}")
    public String bookAppointmentForm(@PathVariable Long doctorId, Model model) {
        Doctor doctor = doctorService.findById(doctorId).orElseThrow();
        model.addAttribute("doctor", doctor);
        return "patient/book-appointment";
    }

    @PostMapping("/book-appointment")
    public String bookAppointment(
            @RequestParam Long doctorId,
            @RequestParam String dateTime,
            Authentication authentication) {

        User patient = userService.findByUsername(authentication.getName()).orElseThrow();
        Doctor doctor = doctorService.findById(doctorId).orElseThrow();

        Appointment appointment = new Appointment();
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setDateTime(LocalDateTime.parse(dateTime));
        appointment.setStatus(AppointmentStatus.PENDING);

        appointmentService.createAppointment(appointment);

        notificationService.createNotification(
                doctor.getUser(),
                "Новая запись",
                "У вас новая запись от пациента " + patient.getFullName(),
                "INFO"
        );

        return "redirect:/patient/dashboard?booked";
    }

    @PostMapping("/cancel-appointment/{id}")
    public String cancelAppointment(@PathVariable Long id) {
        appointmentService.updateStatus(id, AppointmentStatus.CANCELLED);
        return "redirect:/patient/dashboard?cancelled";
    }

    @GetMapping("/chat/{appointmentId}")
    public String chat(@PathVariable Long appointmentId, Authentication authentication, Model model) {
        Appointment appointment = appointmentService.findById(appointmentId).orElseThrow();
        List<ChatMessage> messages = chatService.getMessages(appointmentId);

        User currentUser = userService.findByUsername(authentication.getName()).orElseThrow();

        model.addAttribute("appointment", appointment);
        model.addAttribute("messages", messages);
        model.addAttribute("currentUserId", currentUser.getId());

        return "patient/chat";
    }

    @PostMapping("/chat/send")
    @ResponseBody
    public String sendMessage(
            @RequestParam Long appointmentId,
            @RequestParam String message,
            Authentication authentication) {

        User sender = userService.findByUsername(authentication.getName()).orElseThrow();
        Appointment appointment = appointmentService.findById(appointmentId).orElseThrow();

        ChatMessage chatMessage = new ChatMessage();
        chatMessage.setAppointment(appointment);
        chatMessage.setSender(sender);
        chatMessage.setMessage(message);

        chatService.sendMessage(chatMessage);

        User receiver = appointment.getDoctor().getUser().getId().equals(sender.getId())
                ? appointment.getPatient()
                : appointment.getDoctor().getUser();

        notificationService.createNotification(
                receiver,
                "Новое сообщение",
                "У вас новое сообщение от " + sender.getFullName(),
                "INFO"
        );

        return "OK";
    }

    @PostMapping("/review/add")
    public String addReview(
            @RequestParam Long doctorId,
            @RequestParam Long appointmentId,
            @RequestParam Integer rating,
            @RequestParam String comment,
            Authentication authentication) {

        User patient = userService.findByUsername(authentication.getName()).orElseThrow();
        Doctor doctor = doctorService.findById(doctorId).orElseThrow();

        Review review = new Review();
        review.setDoctor(doctor);
        review.setPatient(patient);
        review.setRating(rating);
        review.setComment(comment);

        reviewService.createReview(review);

        return "redirect:/patient/doctor/" + doctorId + "?reviewed";
    }

    @GetMapping("/notifications")
    public String notifications(Authentication authentication, Model model) {
        User user = userService.findByUsername(authentication.getName()).orElseThrow();
        List<Notification> notifications = notificationService.getUserNotifications(user.getId());

        model.addAttribute("notifications", notifications);
        return "patient/notifications";
    }

    @PostMapping("/notifications/mark-read/{id}")
    @ResponseBody
    public String markNotificationAsRead(@PathVariable Long id) {
        notificationService.markAsRead(id);
        return "OK";
    }
}
