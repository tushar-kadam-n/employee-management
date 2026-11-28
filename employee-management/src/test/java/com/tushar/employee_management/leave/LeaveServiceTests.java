package com.tushar.employee_management.leave;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import com.tushar.employee_management.employee.BusinessConflictException;
import com.tushar.employee_management.employee.EmployeeRepository;

class LeaveServiceTests {
    @Test void overlappingPendingLeaveIsRejected() {
        LeaveRequestRepository requests=mock(LeaveRequestRepository.class); LeaveTypeRepository types=mock(LeaveTypeRepository.class); LeaveBalanceRepository balances=mock(LeaveBalanceRepository.class); EmployeeRepository employees=mock(EmployeeRepository.class);
        when(requests.existsByEmployee_IdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(2L,LeaveStatus.PENDING,LocalDate.of(2026,6,5),LocalDate.of(2026,6,2))).thenReturn(true);
        LeaveService service=new LeaveService(requests,types,balances,employees);
        var input=new com.tushar.employee_management.dto.LeaveRequestInput(2L,1L,LocalDate.of(2026,6,2),LocalDate.of(2026,6,5),"Family event");
        assertThrows(BusinessConflictException.class,()->service.apply(input, "user@example.test"));
    }
}
