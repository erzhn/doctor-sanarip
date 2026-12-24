package com.telemedicine.system.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Страницы-заглушки, предусмотренные техническим заданием. */
@Controller
public class StubController {

    @GetMapping("/video-consultation")
    public String videoConsultation() {
        return "stubs/video-consultation";
    }

    @GetMapping("/payment")
    public String payment() {
        return "stubs/payment";
    }
}
