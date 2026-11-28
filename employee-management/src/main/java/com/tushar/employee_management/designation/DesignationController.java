package com.tushar.employee_management.designation;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.tushar.employee_management.dto.DesignationRequest;
import com.tushar.employee_management.dto.DesignationResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController
public class DesignationController {
    private final DesignationService service;
    public DesignationController(DesignationService service) { this.service=service; }
    @GetMapping("/designations") @PreAuthorize("hasAnyRole('ADMIN','HR','MANAGER')") public List<DesignationResponse> list() { return service.list(); }
    @PostMapping("/designations") @PreAuthorize("hasAnyRole('ADMIN','HR')") @ResponseStatus(HttpStatus.CREATED) public DesignationResponse create(@Valid @RequestBody DesignationRequest request) { return service.create(request); }
    @PutMapping("/designations/{id}") @PreAuthorize("hasAnyRole('ADMIN','HR')") public DesignationResponse update(@PathVariable Long id, @Valid @RequestBody DesignationRequest request) { return service.update(id,request); }
    @DeleteMapping("/designations/{id}") @PreAuthorize("hasAnyRole('ADMIN','HR')") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable Long id) { service.delete(id); }
}
