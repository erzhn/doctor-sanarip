package com.telemedicine.system.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;

/** Страница, с которой пришёл запрос: туда возвращаются после действия, не теряя поиск и номер страницы. */
final class PreviousPage {

    private PreviousPage() {
    }

    static String redirect(HttpServletRequest request, String fallback) {
        return "redirect:" + path(request, fallback);
    }

    /** Чужой адрес не используется: берётся только путь. */
    private static String path(HttpServletRequest request, String fallback) {
        String referer = request.getHeader("Referer");
        if (referer == null) {
            return fallback;
        }
        try {
            URI uri = URI.create(referer);
            String path = uri.getRawPath();
            boolean samePage = request.getMethod().equals("GET") && request.getRequestURI().equals(path);
            if (path == null || !path.startsWith("/") || path.startsWith("//") || samePage) {
                return fallback;
            }
            return uri.getRawQuery() == null ? path : path + "?" + uri.getRawQuery();
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
