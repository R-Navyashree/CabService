package com.lnt.ridedesk.admin;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// Two CSRF endpoints:
//   /api/csrf        — public, used by the login page to get a token before authentication
//   /api/admin/csrf  — protected, used by the dashboard JS for state-changing actions (Phase 4+)
// Both return the same token for the current session; the split is just for clarity in security rules.
@RestController
public class CsrfController {

    @GetMapping({"/api/csrf", "/api/admin/csrf"})
    public Map<String, String> csrf(HttpServletRequest request) {
        CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        return Map.of(
            "token",      token.getToken(),
            "headerName", token.getHeaderName()
        );
    }
}
