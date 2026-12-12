package com.lnt.ridedesk.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// Exposes non-secret config values to the frontend.
// The WhatsApp number is not secret but we keep it in one place (application.properties).
@RestController
public class AppConfigController {

    @Value("${app.whatsapp.business-number}")
    private String whatsappNumber;

    @GetMapping("/api/config")
    public Map<String, String> getConfig() {
        return Map.of("whatsappNumber", whatsappNumber);
    }
}
