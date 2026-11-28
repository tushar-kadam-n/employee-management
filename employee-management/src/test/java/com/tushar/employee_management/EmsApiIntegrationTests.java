package com.tushar.employee_management;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import com.tushar.employee_management.auth.LoginResponse;
import com.tushar.employee_management.auth.UserAccount;
import com.tushar.employee_management.auth.UserAccountRepository;
import com.tushar.employee_management.auth.UserRole;
import com.tushar.employee_management.employee.Employee;
import com.tushar.employee_management.employee.EmployeeRepository;
import com.tushar.employee_management.dto.EmployeeResponseDTO;
import com.tushar.employee_management.dto.DepartmentResponse;
import com.tushar.employee_management.dto.DesignationResponse;
import com.tushar.employee_management.dto.AttendanceResponse;
import com.tushar.employee_management.dto.LeaveRequestResponse;
import com.tushar.employee_management.dto.LeaveTypeResponse;
import com.tushar.employee_management.dto.LeaveBalanceResponse;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@AutoConfigureTestRestTemplate
class EmsApiIntegrationTests {
    @Autowired TestRestTemplate http;
    @Autowired UserAccountRepository userAccounts;
    @Autowired EmployeeRepository employees;
    @Autowired PasswordEncoder passwordEncoder;
    private String adminToken;

    @BeforeEach void authenticateAsAdmin() {
        String email="ems-integration-admin@example.test", password="Integration!Pass2026";
        UserAccount account=userAccounts.findByEmailIgnoreCase(email).orElseGet(UserAccount::new);
        account.setEmail(email); account.setDisplayName("Integration Admin"); account.setPasswordHash(passwordEncoder.encode(password)); account.setRole(UserRole.ADMIN); account.setEnabled(true);
        userAccounts.save(account);
        LoginResponse login=http.postForObject("/auth/login",Map.of("email",email,"password",password),LoginResponse.class);
        assertNotNull(login); assertNotNull(login.accessToken()); adminToken=login.accessToken();
        http.getRestTemplate().getInterceptors().clear();
        http.getRestTemplate().getInterceptors().add((request,body,execution)->{request.getHeaders().setBearerAuth(adminToken);return execution.execute(request,body);});
    }

    @Test void employeeDepartmentDesignationAttendanceAndLeaveFlowsWork() {
        DepartmentResponse department=http.postForObject("/departments",Map.of("name","Platform","description","Platform engineering"),DepartmentResponse.class);
        assertNotNull(department.id());
        DesignationResponse designation=http.postForObject("/designations",Map.of("name","Engineer","departmentId",department.id()),DesignationResponse.class);
        assertNotNull(designation.id());

        Map<String,Object> input=employeeInput("Jordan Lee","jordan@example.test",department,designation);
        ResponseEntity<EmployeeResponseDTO> created=http.postForEntity("/employees",input,EmployeeResponseDTO.class);
        assertEquals(HttpStatus.CREATED,created.getStatusCode());
        EmployeeResponseDTO employee=created.getBody(); assertNotNull(employee); assertNotNull(employee.id());
        assertEquals("Jordan Lee",employee.name()); assertEquals("Engineer",employee.designation());
        assertEquals(HttpStatus.OK,http.getForEntity("/employees/{id}",EmployeeResponseDTO.class,employee.id()).getStatusCode());

        Map<String,Object> updatedInput=employeeInput("Jordan Rivers","jordan@example.test",department,designation);
        http.put("/employees/{id}",updatedInput,employee.id());
        assertEquals("Jordan Rivers",http.getForObject("/employees/{id}",EmployeeResponseDTO.class,employee.id()).name());
        ResponseEntity<EmployeeResponseDTO[]> list=http.getForEntity("/employees?status=ACTIVE&sortBy=name",EmployeeResponseDTO[].class);
        assertTrue(list.getStatusCode().is2xxSuccessful()); assertEquals(1,list.getBody().length);

        ResponseEntity<DepartmentResponse[]> deptList=http.getForEntity("/departments",DepartmentResponse[].class);
        assertEquals(1,deptList.getBody().length); assertEquals(1,deptList.getBody()[0].employeeCount());
        ResponseEntity<Map> managerUpdate=http.exchange("/departments/{id}",HttpMethod.PUT,new HttpEntity<>(Map.of("name","Platform","managerId",employee.id()),jsonHeaders()),Map.class,department.id());
        assertEquals(HttpStatus.OK,managerUpdate.getStatusCode());

        ResponseEntity<AttendanceResponse> checkIn=http.postForEntity("/attendance/check-in",Map.of("employeeId",employee.id()),AttendanceResponse.class);
        assertEquals(HttpStatus.CREATED,checkIn.getStatusCode());
        assertEquals(HttpStatus.CONFLICT,http.postForEntity("/attendance/check-in",Map.of("employeeId",employee.id()),Map.class).getStatusCode());
        assertEquals(HttpStatus.OK,http.postForEntity("/attendance/check-out",Map.of("employeeId",employee.id()),AttendanceResponse.class).getStatusCode());

        LeaveTypeResponse[] types=http.getForObject("/leave/types",LeaveTypeResponse[].class); assertTrue(types.length>=3);
        Map<String,Object> leaveInput=Map.of("employeeId",employee.id(),"leaveTypeId",types[0].id(),"startDate","2026-12-01","endDate","2026-12-02","reason","Personal time");
        LeaveRequestResponse leave=http.postForObject("/leave/requests",leaveInput,LeaveRequestResponse.class); assertEquals("PENDING",leave.status().name());
        Map<String,Object> decision=Map.of("status","APPROVED");
        http.put("/leave/requests/{id}/decision",decision,leave.id());
        ResponseEntity<LeaveBalanceResponse[]> balances=http.getForEntity("/leave/balances?employeeId={id}&year=2026",LeaveBalanceResponse[].class,employee.id());
        assertEquals(3,balances.getBody().length); assertEquals(2.0,balances.getBody()[0].used());

        assertEquals(HttpStatus.CONFLICT,http.exchange("/departments/{id}",HttpMethod.DELETE,HttpEntity.EMPTY,Map.class,department.id()).getStatusCode());
        ResponseEntity<Map> cors=http.exchange("/departments",HttpMethod.OPTIONS,preflight("GET"),Map.class);
        assertEquals("http://localhost:5173",cors.getHeaders().getAccessControlAllowOrigin());
        assertTrue(cors.getHeaders().getAccessControlAllowMethods().contains(HttpMethod.GET));
    }

    @Test void unauthenticatedRequestsAreRejectedAndEmployeeRoleIsRestricted() {
        http.getRestTemplate().getInterceptors().clear();
        assertEquals(HttpStatus.UNAUTHORIZED, http.getForEntity("/employees", Map.class).getStatusCode());

        Employee own = new Employee(); own.setName("Self Example"); own.setDepartment("Example"); own.setFirstName("Self"); own.setLastName("Example"); own.setEmail("self@example.test");
        own = employees.save(own);
        Employee other = new Employee(); other.setName("Other Example"); other.setDepartment("Example"); other.setFirstName("Other"); other.setLastName("Example"); other.setEmail("other@example.test");
        other = employees.save(other);
        UserAccount employeeAccount = new UserAccount();
        employeeAccount.setEmail("self-login@example.test"); employeeAccount.setDisplayName("Self Example");
        employeeAccount.setPasswordHash(passwordEncoder.encode("Employee!Pass2026")); employeeAccount.setRole(UserRole.EMPLOYEE); employeeAccount.setEnabled(true);
        employeeAccount = userAccounts.save(employeeAccount);
        own.setUserAccount(employeeAccount);
        var ownId = own.getId();
        employees.save(own);

        LoginResponse login=http.postForObject("/auth/login",Map.of("email","self-login@example.test","password","Employee!Pass2026"),LoginResponse.class);
        assertNotNull(login); adminToken=login.accessToken();
        http.getRestTemplate().getInterceptors().add((request,body,execution)->{request.getHeaders().setBearerAuth(adminToken);return execution.execute(request,body);});
        ResponseEntity<EmployeeResponseDTO[]> visible=http.getForEntity("/employees",EmployeeResponseDTO[].class);
        assertEquals(HttpStatus.OK,visible.getStatusCode()); assertEquals(1,visible.getBody().length); assertEquals(ownId,visible.getBody()[0].id());
        assertEquals(HttpStatus.FORBIDDEN,http.getForEntity("/employees/{id}",Map.class,other.getId()).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN,http.postForEntity("/departments",Map.of("name","Forbidden"),Map.class).getStatusCode());
        assertEquals(HttpStatus.NO_CONTENT, http.postForEntity("/auth/logout", HttpEntity.EMPTY, Void.class).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, http.getForEntity("/employees", Map.class).getStatusCode());
    }

    private Map<String,Object> employeeInput(String name,String email,DepartmentResponse department,DesignationResponse designation){
        return Map.ofEntries(Map.entry("name",name),Map.entry("firstName",name.split(" ")[0]),Map.entry("lastName",name.split(" ")[1]),Map.entry("email",email),Map.entry("department",department.name()),Map.entry("departmentId",department.id()),Map.entry("designation",designation.name()),Map.entry("designationId",designation.id()),Map.entry("dateOfJoining","2026-01-01"),Map.entry("employmentType","FULL_TIME"),Map.entry("employmentStatus","ACTIVE"));
    }
    private HttpEntity<Void> preflight(String method){HttpHeaders headers=new HttpHeaders();headers.setOrigin("http://localhost:5173");headers.setAccessControlRequestMethod(HttpMethod.valueOf(method));headers.setAccessControlRequestHeaders(java.util.List.of("content-type","accept"));return new HttpEntity<>(headers);}
    private HttpHeaders jsonHeaders(){HttpHeaders headers=new HttpHeaders();headers.setContentType(MediaType.APPLICATION_JSON);return headers;}
}
