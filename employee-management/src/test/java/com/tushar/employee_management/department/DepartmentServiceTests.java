package com.tushar.employee_management.department;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import com.tushar.employee_management.employee.BusinessConflictException;
import com.tushar.employee_management.employee.Department;
import com.tushar.employee_management.employee.DepartmentRepository;
import com.tushar.employee_management.employee.DesignationRepository;
import com.tushar.employee_management.employee.EmployeeRepository;

class DepartmentServiceTests {
    @Test void departmentWithEmployeesCannotBeDeleted(){
        DepartmentRepository departments=mock(DepartmentRepository.class); EmployeeRepository employees=mock(EmployeeRepository.class); DesignationRepository designations=mock(DesignationRepository.class);
        Department department=new Department(); department.setName("Operations");
        when(departments.findById(1L)).thenReturn(Optional.of(department));
        when(employees.countByDepartmentRecord_Id(1L)).thenReturn(2L);
        DepartmentService service=new DepartmentService(departments,employees,designations);
        assertThrows(BusinessConflictException.class,()->service.delete(1L));
    }
}
