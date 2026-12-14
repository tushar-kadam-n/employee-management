package com.tushar.employee_management.dashboard;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;
import com.tushar.employee_management.dto.DashboardResponse;
import com.tushar.employee_management.dto.PersonalDashboardResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

@RestController
public class DashboardController {
    private final DashboardService service;
    public DashboardController(DashboardService service) { this.service=service; }
    @GetMapping("/dashboard/summary")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public DashboardResponse summary(@RequestParam(defaultValue = "6") int months) {
        return service.summary(months);
    }

    @GetMapping("/dashboard/personal")
    @PreAuthorize("hasAnyRole('MANAGER','EMPLOYEE')")
    public PersonalDashboardResponse personal(@AuthenticationPrincipal Jwt jwt) {
        return service.personal(jwt);
    }
}
