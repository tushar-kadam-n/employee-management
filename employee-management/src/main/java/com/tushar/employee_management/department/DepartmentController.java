package com.tushar.employee_management.department;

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
import com.tushar.employee_management.dto.DepartmentRequest;
import com.tushar.employee_management.dto.DepartmentResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController
public class DepartmentController {
    private final DepartmentService service;
    public DepartmentController(DepartmentService service) { this.service = service; }
    @GetMapping("/departments") @PreAuthorize("hasAnyRole('ADMIN','HR','MANAGER')") public List<DepartmentResponse> list() { return service.list(); }
    @PostMapping("/departments") @PreAuthorize("hasAnyRole('ADMIN','HR')") @ResponseStatus(HttpStatus.CREATED) public DepartmentResponse create(@Valid @RequestBody DepartmentRequest request) { return service.create(request); }
    @PutMapping("/departments/{id}") @PreAuthorize("hasAnyRole('ADMIN','HR')") public DepartmentResponse update(@PathVariable Long id, @Valid @RequestBody DepartmentRequest request) { return service.update(id, request); }
    @DeleteMapping("/departments/{id}") @PreAuthorize("hasAnyRole('ADMIN','HR')") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable Long id) { service.delete(id); }
}
