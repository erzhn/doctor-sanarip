package com.telemedicine.system.controller;

import com.telemedicine.system.security.UserPrincipal;
import com.telemedicine.system.service.NotificationService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public String list(@AuthenticationPrincipal UserPrincipal user, Model model) {
        model.addAttribute("notifications", notificationService.findLatest(user.getId()));
        return "notifications";
    }

    @PostMapping("/{id}/open")
    public String open(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        return "redirect:" + notificationService.open(user.getId(), id);
    }

    @PostMapping("/read-all")
    public String readAll(@AuthenticationPrincipal UserPrincipal user) {
        notificationService.markAllRead(user.getId());
        return "redirect:/notifications";
    }

    @ResponseBody
    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount(@AuthenticationPrincipal UserPrincipal user) {
        return Map.of("count", notificationService.countUnread(user.getId()));
    }
}
