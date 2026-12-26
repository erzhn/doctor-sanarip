package com.telemedicine.system.config;

import com.telemedicine.system.security.UserPrincipal;
import com.telemedicine.system.service.NotificationService;
import com.telemedicine.system.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Добавляет на каждую страницу вошедшего пользователя и число непрочитанных уведомлений. */
@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    private final UserService userService;
    private final NotificationService notificationService;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler, ModelAndView page) {
                if (page == null || page.getViewName() == null || page.getViewName().startsWith("redirect:")) {
                    return;
                }
                // Страница сбоя не обращается к базе: причиной может быть именно она
                if (response.getStatus() >= HttpServletResponse.SC_INTERNAL_SERVER_ERROR) {
                    return;
                }
                if (request.getUserPrincipal() instanceof Authentication auth
                        && auth.getPrincipal() instanceof UserPrincipal user) {
                    page.addObject("currentUser", userService.getById(user.getId()));
                    page.addObject("unreadCount", notificationService.countUnread(user.getId()));
                }
            }
        });
    }
}
