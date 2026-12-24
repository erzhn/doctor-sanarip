package com.telemedicine.system.controller;

import com.telemedicine.system.model.User;
import com.telemedicine.system.service.NotificationService;
import com.telemedicine.system.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ApiController {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private UserService userService;

    @GetMapping("/notifications/unread-count")
    public Map<String, Long> getUnreadNotificationsCount(Authentication authentication) {
        User user = userService.findByUsername(authentication.getName()).orElseThrow();
        Long count = notificationService.getUnreadCount(user.getId());

        Map<String, Long> response = new HashMap<>();
        response.put("count", count);
        return response;
    }
}