package com.tushar.employee_management;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.time.Instant;
import java.time.LocalDate;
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
import org.springframework.test.context.TestPropertySource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import com.tushar.employee_management.auth.LoginResponse;
import com.tushar.employee_management.auth.UserAccount;
import com.tushar.employee_management.auth.UserAccountRepository;
import com.tushar.employee_management.auth.UserRole;
import com.tushar.employee_management.auth.AccountActionToken;
import com.tushar.employee_management.auth.AccountActionTokenRepository;
import com.tushar.employee_management.auth.AccountTokenType;
import com.tushar.employee_management.auth.MobileOtp;
import com.tushar.employee_management.auth.MobileOtpRepository;
import com.tushar.employee_management.notification.EmailDelivery;
import com.tushar.employee_management.notification.SmsDelivery;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.dao.DataIntegrityViolationException;
import org.mockito.ArgumentCaptor;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import com.tushar.employee_management.employee.Employee;
import com.tushar.employee_management.employee.EmploymentStatus;
import com.tushar.employee_management.employee.EmployeeRepository;
import com.tushar.employee_management.dto.EmployeeResponseDTO;
import com.tushar.employee_management.dto.DepartmentResponse;
import com.tushar.employee_management.dto.DesignationResponse;
import com.tushar.employee_management.dto.AttendanceResponse;
import com.tushar.employee_management.dto.LeaveRequestResponse;
import com.tushar.employee_management.dto.LeaveTypeResponse;
import com.tushar.employee_management.dto.LeaveBalanceResponse;
import com.tushar.employee_management.leave.LeaveBalance;
import com.tushar.employee_management.leave.LeaveBalanceRepository;
import com.tushar.employee_management.leave.LeaveType;
import com.tushar.employee_management.leave.LeaveTypeRepository;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@TestPropertySource(properties = "app.security.email-action.cooldown-seconds=1")
@AutoConfigureTestRestTemplate
class EmsApiIntegrationTests {
    @Autowired
    TestRestTemplate http;
    @Autowired
    UserAccountRepository userAccounts;
    @Autowired
    EmployeeRepository employees;
    @Autowired
    LeaveBalanceRepository leaveBalances;
    @Autowired
    LeaveTypeRepository leaveTypes;
    @Autowired
    AccountActionTokenRepository actionTokens;
    @Autowired
    MobileOtpRepository mobileOtps;
    @Autowired
    PasswordEncoder passwordEncoder;
    @MockitoBean
    EmailDelivery emailDelivery;
    @MockitoBean
    SmsDelivery smsDelivery;
    private String adminToken;
    private String refreshCookie;

    @BeforeEach
    void authenticateAsAdmin() {
        http.getRestTemplate().getInterceptors().clear();
        String email = "ems-integration-admin@example.test", password = "Integration!Pass2026";
        UserAccount account = userAccounts.findByEmailIgnoreCase(email).orElseGet(UserAccount::new);
        account.setEmail(email);
        account.setDisplayName("Integration Admin");
        account.setPasswordHash(passwordEncoder.encode(password));
        account.setRole(UserRole.ADMIN);
        account.setEnabled(true);
        account.setEmailVerified(true);
        account.clearFailedLogins();
        userAccounts.save(account);
        ResponseEntity<LoginResponse> loginResponse = http.postForEntity("/auth/login",
                Map.of("email", email, "password", password), LoginResponse.class);
        LoginResponse login = loginResponse.getBody();
        assertNotNull(login, "login status=" + loginResponse.getStatusCode() + " body=" + loginResponse.getBody());
        assertNotNull(login.accessToken());
        adminToken = login.accessToken();
        refreshCookie = loginResponse.getHeaders().getFirst(HttpHeaders.SET_COOKIE).split(";", 2)[0];
        http.getRestTemplate().getInterceptors().clear();
        http.getRestTemplate().getInterceptors().add((request, body, execution) -> {
            if (adminToken != null)
                request.getHeaders().setBearerAuth(adminToken);
            return execution.execute(request, body);
        });
    }

    @Test
    void employeeDepartmentDesignationAttendanceAndLeaveFlowsWork() {
        DepartmentResponse department = http.postForObject("/departments",
                Map.of("name", "Platform", "description", "Platform engineering"), DepartmentResponse.class);
        assertNotNull(department.id());
        DesignationResponse designation = http.postForObject("/designations",
                Map.of("name", "Engineer", "departmentId", department.id()), DesignationResponse.class);
        assertNotNull(designation.id());

        Map<String, Object> input = employeeInput("Jordan Lee", "jordan@example.test", department, designation);
        ResponseEntity<EmployeeResponseDTO> created = http.postForEntity("/employees", input,
                EmployeeResponseDTO.class);
        assertEquals(HttpStatus.CREATED, created.getStatusCode());
        EmployeeResponseDTO employee = created.getBody();
        assertNotNull(employee);
        assertNotNull(employee.id());
        assertEquals("Jordan Lee", employee.name());
        assertEquals("Engineer", employee.designation());
        assertEquals(HttpStatus.OK,
                http.getForEntity("/employees/{id}", EmployeeResponseDTO.class, employee.id()).getStatusCode());

        Map<String, Object> updatedInput = employeeInput("Jordan Rivers", "jordan@example.test", department,
                designation);
        http.put("/employees/{id}", updatedInput, employee.id());
        assertEquals("Jordan Rivers",
                http.getForObject("/employees/{id}", EmployeeResponseDTO.class, employee.id()).name());
        ResponseEntity<EmployeeResponseDTO[]> list = http.getForEntity("/employees?status=ACTIVE&sortBy=name",
                EmployeeResponseDTO[].class);
        assertTrue(list.getStatusCode().is2xxSuccessful());
        assertEquals(1, list.getBody().length);

        ResponseEntity<DepartmentResponse[]> deptList = http.getForEntity("/departments", DepartmentResponse[].class);
        assertEquals(1, deptList.getBody().length);
        assertEquals(1, deptList.getBody()[0].employeeCount());
        ResponseEntity<Map> managerUpdate = http.exchange("/departments/{id}", HttpMethod.PUT,
                new HttpEntity<>(Map.of("name", "Platform", "managerId", employee.id()), jsonHeaders()), Map.class,
                department.id());
        assertEquals(HttpStatus.OK, managerUpdate.getStatusCode());

        ResponseEntity<AttendanceResponse> checkIn = http.postForEntity("/attendance/check-in",
                Map.of("employeeId", employee.id()), AttendanceResponse.class);
        assertEquals(HttpStatus.CREATED, checkIn.getStatusCode());
        assertEquals(HttpStatus.CONFLICT, http
                .postForEntity("/attendance/check-in", Map.of("employeeId", employee.id()), Map.class).getStatusCode());
        assertEquals(HttpStatus.OK, http
                .postForEntity("/attendance/check-out", Map.of("employeeId", employee.id()), AttendanceResponse.class)
                .getStatusCode());

        LeaveTypeResponse[] types = http.getForObject("/leave/types", LeaveTypeResponse[].class);
        assertTrue(types.length >= 3);
        LocalDate leaveStart = LocalDate.now().plusDays(1);
        Map<String, Object> leaveInput = Map.of("employeeId", employee.id(), "leaveTypeId", types[0].id(), "startDate",
                leaveStart.toString(), "endDate", leaveStart.plusDays(1).toString(), "reason", "Personal time");
        LeaveRequestResponse leave = http.postForObject("/leave/requests", leaveInput, LeaveRequestResponse.class);
        assertEquals("PENDING", leave.status().name());
        Map<String, Object> decision = Map.of("status", "APPROVED");
        http.put("/leave/requests/{id}/decision", decision, leave.id());
        ResponseEntity<LeaveBalanceResponse[]> balances = http.getForEntity(
                "/leave/balances?employeeId={id}&year={year}", LeaveBalanceResponse[].class, employee.id(),
                leaveStart.getYear());
        assertEquals(3, balances.getBody().length);
        assertEquals(2.0, balances.getBody()[0].used());

        assertEquals(HttpStatus.CONFLICT,
                http.exchange("/departments/{id}", HttpMethod.DELETE, HttpEntity.EMPTY, Map.class, department.id())
                        .getStatusCode());
        ResponseEntity<Map> cors = http.exchange("/departments", HttpMethod.OPTIONS, preflight("GET"), Map.class);
        assertEquals("http://localhost:5173", cors.getHeaders().getAccessControlAllowOrigin());
        assertTrue(cors.getHeaders().getAccessControlAllowMethods().contains(HttpMethod.GET));
    }

    @Test
    void unauthenticatedRequestsAreRejectedAndEmployeeRoleIsRestricted() {
        http.getRestTemplate().getInterceptors().clear();
        assertEquals(HttpStatus.UNAUTHORIZED, http.getForEntity("/employees", Map.class).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, http.getForEntity("/profile/image", Map.class).getStatusCode());

        Employee own = new Employee();
        own.setName("Self Example");
        own.setDepartment("Example");
        own.setFirstName("Self");
        own.setLastName("Example");
        own.setEmail("self@example.test");
        own = employees.save(own);
        Employee other = new Employee();
        other.setName("Other Example");
        other.setDepartment("Example");
        other.setFirstName("Other");
        other.setLastName("Example");
        other.setEmail("other@example.test");
        other = employees.save(other);
        UserAccount employeeAccount = new UserAccount();
        employeeAccount.setEmail("self-login@example.test");
        employeeAccount.setDisplayName("Self Example");
        employeeAccount.setPasswordHash(passwordEncoder.encode("Employee!Pass2026"));
        employeeAccount.setRole(UserRole.EMPLOYEE);
        employeeAccount.setEnabled(true);
        employeeAccount = userAccounts.save(employeeAccount);
        own.setUserAccount(employeeAccount);
        var ownId = own.getId();
        employees.save(own);

        LoginResponse login = http.postForObject("/auth/login",
                Map.of("email", "self-login@example.test", "password", "Employee!Pass2026"), LoginResponse.class);
        assertNotNull(login);
        adminToken = login.accessToken();
        http.getRestTemplate().getInterceptors().add((request, body, execution) -> {
            request.getHeaders().setBearerAuth(adminToken);
            return execution.execute(request, body);
        });
        ResponseEntity<EmployeeResponseDTO[]> visible = http.getForEntity("/employees", EmployeeResponseDTO[].class);
        assertEquals(HttpStatus.OK, visible.getStatusCode());
        assertEquals(1, visible.getBody().length);
        assertEquals(ownId, visible.getBody()[0].id());
        assertEquals(HttpStatus.FORBIDDEN,
                http.getForEntity("/employees/{id}", Map.class, other.getId()).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN,
                http.postForEntity("/departments", Map.of("name", "Forbidden"), Map.class).getStatusCode());
        assertEquals(HttpStatus.NO_CONTENT,
                http.postForEntity("/auth/logout", HttpEntity.EMPTY, Void.class).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, http.getForEntity("/employees", Map.class).getStatusCode());
    }

    @Test
    void seededEmployeeIdentitiesAreAuthenticatedAndScopedByTheirLinkedAccount() {
        http.getRestTemplate().getInterceptors().clear();
        Employee aarav = testEmployee("Aarav Mehta", "aarav.mehta@northstar.example.test");
        Employee ishita = testEmployee("Ishita Rao", "ishita.rao@northstar.example.test");
        ishita.setReportingManager(aarav);
        employees.save(ishita);
        Employee peer = testEmployee("Kabir Nair", "kabir.nair@northstar.example.test");

        UserAccount aaravAccount = employeeLoginAccount(aarav, UserRole.MANAGER, "Aarav!TestPass2026");
        UserAccount ishitaAccount = employeeLoginAccount(ishita, UserRole.EMPLOYEE, "Ishita!TestPass2026");
        UserAccount peerAccount = employeeLoginAccount(peer, UserRole.EMPLOYEE, "Kabir!TestPass2026");

        ResponseEntity<LoginResponse> aaravLogin = http.postForEntity("/auth/login", Map.of(
                "email", aarav.getEmail(), "password", "Aarav!TestPass2026"), LoginResponse.class);
        ResponseEntity<LoginResponse> ishitaLogin = http.postForEntity("/auth/login", Map.of(
                "email", ishita.getEmail(), "password", "Ishita!TestPass2026"), LoginResponse.class);
        ResponseEntity<LoginResponse> peerLogin = http.postForEntity("/auth/login", Map.of(
                "email", peer.getEmail(), "password", "Kabir!TestPass2026"), LoginResponse.class);
        assertEquals(HttpStatus.OK, aaravLogin.getStatusCode());
        assertEquals(HttpStatus.OK, ishitaLogin.getStatusCode());
        assertEquals(HttpStatus.OK, peerLogin.getStatusCode());

        LoginResponse aaravSession = aaravLogin.getBody();
        LoginResponse ishitaSession = ishitaLogin.getBody();
        LoginResponse peerSession = peerLogin.getBody();
        assertNotNull(aaravSession);
        assertNotNull(ishitaSession);
        assertNotNull(peerSession);
        assertEquals(aarav.getId(), aaravSession.user().employeeId());
        assertEquals("Aarav Mehta", aaravSession.user().fullName());
        assertEquals(UserRole.MANAGER, aaravSession.user().role());
        assertEquals(ishita.getId(), ishitaSession.user().employeeId());
        assertEquals("Ishita Rao", ishitaSession.user().fullName());
        assertEquals(UserRole.EMPLOYEE, ishitaSession.user().role());

        assertEquals("Aarav Mehta", authorizedGet("/dashboard/personal", aaravSession.accessToken(),
                com.tushar.employee_management.dto.PersonalDashboardResponse.class).getBody().employeeName());
        assertEquals("Ishita Rao", authorizedGet("/dashboard/personal", ishitaSession.accessToken(),
                com.tushar.employee_management.dto.PersonalDashboardResponse.class).getBody().employeeName());
        assertEquals(HttpStatus.FORBIDDEN,
                authorizedGet("/dashboard/summary", aaravSession.accessToken(), Map.class).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN,
                authorizedGet("/dashboard/summary", ishitaSession.accessToken(), Map.class).getStatusCode());
        assertEquals(HttpStatus.OK, authorizedGet("/dashboard/summary", adminToken, Map.class).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN,
                authorizedGet("/dashboard/personal", adminToken, Map.class).getStatusCode());

        assertEquals(HttpStatus.OK, authorizedGet("/employees/{id}", aaravSession.accessToken(),
                EmployeeResponseDTO.class, ishita.getId()).getStatusCode()); // Ishita is Aarav's direct report.
        assertEquals(1, authorizedGet("/employees", ishitaSession.accessToken(), List.class).getBody().size());
        assertEquals(HttpStatus.FORBIDDEN, authorizedGet("/employees/{id}", ishitaSession.accessToken(),
                Map.class, aarav.getId()).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, authorizedGet("/employees/{id}", aaravSession.accessToken(),
                Map.class, peer.getId()).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, authorizedGet("/attendance/monthly?employeeId={id}&year=2026&month=11",
                ishitaSession.accessToken(), Map.class, aarav.getId()).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, authorizedGet("/leave/balances?employeeId={id}&year=2026",
                peerSession.accessToken(), Map.class, ishita.getId()).getStatusCode());
        assertEquals(3, authorizedGet("/leave/balances?employeeId={id}&year=2026",
                ishitaSession.accessToken(), List.class, ishita.getId()).getBody().size());

        assertEquals(HttpStatus.FORBIDDEN, authorizedPost("/departments", aaravSession.accessToken(),
                Map.of("name", "Manager Forbidden"), Map.class).getStatusCode());
        UserAccount hr = new UserAccount();
        hr.setEmail("scope-test-hr@example.test");
        hr.setDisplayName("Scope Test HR");
        hr.setPasswordHash(passwordEncoder.encode("Scope!HrPass2026"));
        hr.setRole(UserRole.HR);
        hr.setEnabled(true);
        hr.setEmailVerified(true);
        userAccounts.save(hr);
        ResponseEntity<LoginResponse> hrLogin = http.postForEntity("/auth/login", Map.of(
                "email", hr.getEmail(), "password", "Scope!HrPass2026"), LoginResponse.class);
        assertEquals(HttpStatus.OK, hrLogin.getStatusCode());
        assertEquals(HttpStatus.OK, authorizedGet("/dashboard/summary", hrLogin.getBody().accessToken(),
                Map.class).getStatusCode());
        ResponseEntity<Map> hrPersonalDashboard = authorizedGet("/dashboard/personal",
                hrLogin.getBody().accessToken(), Map.class);
        assertEquals(HttpStatus.FORBIDDEN, hrPersonalDashboard.getStatusCode());
        ResponseEntity<Map> hrDepartment = authorizedPost("/departments", hrLogin.getBody().accessToken(),
                Map.of("name", "HR Scope Test"), Map.class);
        assertEquals(HttpStatus.CREATED, hrDepartment.getStatusCode());
        Long hrDepartmentId = ((Number) hrDepartment.getBody().get("id")).longValue();
        assertEquals(HttpStatus.NO_CONTENT,
                authorizedDelete("/departments/{id}", adminToken, hrDepartmentId).getStatusCode());
        assertEquals(HttpStatus.OK, authorizedGet("/employees", adminToken, List.class).getStatusCode());
    }

    @Test
    void employeeDashboardRejectsAccountsWithoutEmployeeContextWithReadableError() {
        http.getRestTemplate().getInterceptors().clear();
        UserAccount unlinked = new UserAccount();
        unlinked.setEmail("unlinked-manager-dashboard@example.test");
        unlinked.setDisplayName("Unlinked Manager");
        unlinked.setPasswordHash(passwordEncoder.encode("Unlinked!Pass2026"));
        unlinked.setRole(UserRole.MANAGER);
        unlinked.setEnabled(true);
        unlinked.setEmailVerified(true);
        userAccounts.save(unlinked);

        ResponseEntity<LoginResponse> login = http.postForEntity("/auth/login", Map.of(
                "email", unlinked.getEmail(), "password", "Unlinked!Pass2026"), LoginResponse.class);
        assertEquals(HttpStatus.OK, login.getStatusCode());
        assertNull(login.getBody().user().employeeId());
        ResponseEntity<Map> dashboard = authorizedGet("/dashboard/personal", login.getBody().accessToken(), Map.class);

        assertEquals(HttpStatus.FORBIDDEN, dashboard.getStatusCode());
        assertTrue(String.valueOf(dashboard.getBody().get("message")).contains("not linked to an employee record"));

        UserAccount unlinkedEmployee = new UserAccount();
        unlinkedEmployee.setEmail("unlinked-employee-dashboard@example.test");
        unlinkedEmployee.setDisplayName("Unlinked Employee");
        unlinkedEmployee.setPasswordHash(passwordEncoder.encode("Unlinked!Pass2026"));
        unlinkedEmployee.setRole(UserRole.EMPLOYEE);
        unlinkedEmployee.setEnabled(true);
        unlinkedEmployee.setEmailVerified(true);
        userAccounts.save(unlinkedEmployee);
        ResponseEntity<LoginResponse> employeeLogin = http.postForEntity("/auth/login", Map.of(
                "email", unlinkedEmployee.getEmail(), "password", "Unlinked!Pass2026"), LoginResponse.class);
        assertEquals(HttpStatus.FORBIDDEN, authorizedGet("/dashboard/personal",
                employeeLogin.getBody().accessToken(), Map.class).getStatusCode());

        Employee employee = testEmployee("Recovered Manager", unlinked.getEmail());
        ResponseEntity<Map> linked = authorizedPatch("/accounts/{id}/employee",
                Map.of("employeeId", employee.getId()), adminToken, unlinked.getId());
        assertEquals(HttpStatus.OK, linked.getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, authorizedGet("/dashboard/personal",
                login.getBody().accessToken(), Map.class).getStatusCode());

        HttpHeaders refreshHeaders = new HttpHeaders();
        refreshHeaders.add(HttpHeaders.COOKIE,
                login.getHeaders().getFirst(HttpHeaders.SET_COOKIE).split(";", 2)[0]);
        ResponseEntity<LoginResponse> refreshed = http.exchange("/auth/refresh", HttpMethod.POST,
                new HttpEntity<>(Map.of(), refreshHeaders), LoginResponse.class);
        assertEquals(HttpStatus.OK, refreshed.getStatusCode());
        assertEquals(employee.getId(), refreshed.getBody().user().employeeId());
        assertEquals(HttpStatus.OK, authorizedGet("/dashboard/personal",
                refreshed.getBody().accessToken(), Map.class).getStatusCode());
    }

    @Test
    void roleChangeInvalidatesOldDashboardTokenAndFreshLoginUsesLinkedEmployeeContext() {
        http.getRestTemplate().getInterceptors().clear();
        Employee employee = testEmployee("Dashboard Role Change", "dashboard-role-change@example.test");
        UserAccount account = employeeLoginAccount(employee, UserRole.EMPLOYEE, "Dashboard!Pass2026");
        ResponseEntity<LoginResponse> oldLogin = http.postForEntity("/auth/login", Map.of(
                "email", account.getEmail(), "password", "Dashboard!Pass2026"), LoginResponse.class);
        assertEquals(HttpStatus.OK, oldLogin.getStatusCode());

        ResponseEntity<Map> changedRole = authorizedPatch("/accounts/{id}/role",
                Map.of("role", "MANAGER"), adminToken, account.getId());
        assertEquals(HttpStatus.OK, changedRole.getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, authorizedGet("/dashboard/personal",
                oldLogin.getBody().accessToken(), Map.class).getStatusCode());

        ResponseEntity<LoginResponse> refreshedLogin = http.postForEntity("/auth/login", Map.of(
                "email", account.getEmail(), "password", "Dashboard!Pass2026"), LoginResponse.class);
        assertEquals(HttpStatus.OK, refreshedLogin.getStatusCode());
        assertEquals(UserRole.MANAGER, refreshedLogin.getBody().user().role());
        assertEquals(employee.getId(), refreshedLogin.getBody().user().employeeId());
        assertEquals(HttpStatus.OK, authorizedGet("/dashboard/personal",
                refreshedLogin.getBody().accessToken(), Map.class).getStatusCode());
    }

    private Employee testEmployee(String name, String email) {
        Employee employee = new Employee();
        employee.setName(name);
        employee.setDepartment("Engineering");
        employee.setEmail(email);
        employee.setEmploymentStatus(EmploymentStatus.INACTIVE);
        return employees.save(employee);
    }

    private UserAccount employeeLoginAccount(Employee employee, UserRole role, String password) {
        UserAccount account = new UserAccount();
        account.setEmail(employee.getEmail());
        account.setDisplayName(employee.getName());
        account.setPasswordHash(passwordEncoder.encode(password));
        account.setRole(role);
        account.setEnabled(true);
        account.setEmailVerified(true);
        account.setSetupRequired(false);
        account = userAccounts.save(account);
        employee.setUserAccount(account);
        employees.save(employee);
        return account;
    }

    private <T> ResponseEntity<T> authorizedGet(String path, String token, Class<T> responseType,
            Object... uriVariables) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return http.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), responseType, uriVariables);
    }

    private <T> ResponseEntity<T> authorizedPost(String path, String token, Object body, Class<T> responseType) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return http.exchange(path, HttpMethod.POST, new HttpEntity<>(body, headers), responseType);
    }

    private ResponseEntity<Map> authorizedPatch(String path, Object body, String token,
            Object... uriVariables) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return http.exchange(path, HttpMethod.PATCH, new HttpEntity<>(body, headers), Map.class, uriVariables);
    }

    private ResponseEntity<Void> authorizedDelete(String path, String token, Object... uriVariables) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return http.exchange(path, HttpMethod.DELETE, new HttpEntity<>(headers), Void.class, uriVariables);
    }

    @Test
    void refreshCookieIsHttpOnlyRotatesAndLogoutRevokesTheSession() {
        assertTrue(refreshCookie.contains("ems_refresh="));
        assertEquals(HttpStatus.UNAUTHORIZED,
                http.postForEntity("/auth/refresh", HttpEntity.EMPTY, Map.class).getStatusCode()); // Cookie-less
                                                                                                   // refresh is
                                                                                                   // rejected.
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.COOKIE, refreshCookie);
        ResponseEntity<LoginResponse> refreshed = http.exchange("/auth/refresh", HttpMethod.POST,
                new HttpEntity<>(Map.of(), headers), LoginResponse.class);
        assertEquals(HttpStatus.OK, refreshed.getStatusCode());
        assertNotNull(refreshed.getBody());
        assertNotNull(refreshed.getBody().accessToken());
        String rotated = refreshed.getHeaders().getFirst(HttpHeaders.SET_COOKIE).split(";", 2)[0];
        assertTrue(refreshed.getHeaders().getFirst(HttpHeaders.SET_COOKIE).toLowerCase().contains("httponly"));
        assertTrue(!refreshCookie.equals(rotated));
        ResponseEntity<Map> reused = http.exchange("/auth/refresh", HttpMethod.POST,
                new HttpEntity<>(Map.of(), headers), Map.class);
        assertEquals(HttpStatus.UNAUTHORIZED, reused.getStatusCode());
    }

    @Test
    void standaloneHrAccountUsesOneTimeSetupLinkInsteadOfAnAdminSuppliedPassword() {
        String email = "invited-employee@example.test";
        clearInvocations(emailDelivery);
        ResponseEntity<Map> created = http.postForEntity("/accounts",
                Map.of("email", email, "displayName", "Invited Employee", "role", "HR"), Map.class);
        assertEquals(HttpStatus.CREATED, created.getStatusCode());
        assertEquals(Boolean.TRUE, created.getBody().get("setupEmailSent"));
        assertEquals("Account created and setup email sent.", created.getBody().get("message"));
        UserAccount invited = userAccounts.findByEmailIgnoreCase(email).orElseThrow();
        assertTrue(invited.isSetupRequired());
        assertEquals(HttpStatus.UNAUTHORIZED,
                http.postForEntity("/auth/login", Map.of("email", email, "password", "Untrusted!Pass2026"), Map.class)
                        .getStatusCode());
        ArgumentCaptor<String> emailBody = ArgumentCaptor.forClass(String.class);
        verify(emailDelivery).send(eq(email), anyString(), emailBody.capture());
        Matcher setupToken = Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(emailBody.getValue());
        assertTrue(setupToken.find());
        String password = "Invitee!Password2026";
        assertEquals(
                HttpStatus.OK, http
                        .postForEntity("/auth/setup-account",
                                Map.of("token", setupToken.group(1), "newPassword", password), Map.class)
                        .getStatusCode());
        assertTrue(userAccounts.findByEmailIgnoreCase(email).orElseThrow().isEmailVerified());
        assertTrue(!userAccounts.findByEmailIgnoreCase(email).orElseThrow().isSetupRequired());
        assertTrue(passwordEncoder.matches(password,
                userAccounts.findByEmailIgnoreCase(email).orElseThrow().getPasswordHash()));
        assertNotNull(
                http.postForObject("/auth/login", Map.of("email", email, "password", password), LoginResponse.class));
        assertEquals(
                HttpStatus.BAD_REQUEST, http
                        .postForEntity("/auth/setup-account",
                                Map.of("token", setupToken.group(1), "newPassword", password), Map.class)
                        .getStatusCode());
    }

    @Test
    void emailFailureKeepsCreatedAccountAndReturnsDeliveryOutcomeWithoutInternalDetails() {
        Employee employee = testEmployee("Mail Failure", "mail-failure@example.test");
        String email = employee.getEmail();
        doThrow(new IllegalStateException("SMTP password=must-not-leak"))
                .when(emailDelivery).send(eq(email), anyString(), anyString());
        ResponseEntity<Map> response = http.postForEntity("/accounts", Map.of(
                "email", email, "displayName", "Mail Failure", "role", "EMPLOYEE", "employeeId", employee.getId()), Map.class);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals(Boolean.FALSE, response.getBody().get("setupEmailSent"));
        assertTrue(String.valueOf(response.getBody().get("message")).contains("could not be delivered"));
        assertTrue(!response.getBody().toString().contains("must-not-leak"));
        UserAccount stored = userAccounts.findByEmailIgnoreCase(email).orElseThrow();
        assertTrue(stored.isSetupRequired());
        assertEquals(employee.getId(), employees.findByUserAccount_Id(stored.getId()).orElseThrow().getId());
    }

    @Test
    void failedResendIsReportedAndRemainsThrottled() throws Exception {
        String email = "resend-failure@example.test";
        http.postForEntity("/accounts", Map.of("email", email, "displayName", "Retry", "role", "HR"), Map.class);
        Long accountId = userAccounts.findByEmailIgnoreCase(email).orElseThrow().getId();
        Thread.sleep(1100);
        doThrow(new IllegalStateException("SMTP credentials are private"))
                .when(emailDelivery).send(eq(email), anyString(), anyString());

        ResponseEntity<Map> failed = http.postForEntity("/accounts/{id}/setup-email", null, Map.class, accountId);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, failed.getStatusCode());
        assertTrue(String.valueOf(failed.getBody().get("message")).contains("could not be delivered"));
        assertTrue(!failed.getBody().toString().contains("private"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS,
                http.postForEntity("/accounts/{id}/setup-email", null, Map.class, accountId).getStatusCode());
    }

    @Test
    void expiredOrUnknownSetupTokensAreRejectedWithoutActivatingTheAccount() throws Exception {
        UserAccount account = new UserAccount();
        account.setEmail("expired-setup@example.test");
        account.setDisplayName("Expired Setup");
        account.setPasswordHash(passwordEncoder.encode("Temporary!Pass2026"));
        account.setRole(UserRole.HR);
        account.setEnabled(true);
        account.setEmailVerified(false);
        account.setSetupRequired(true);
        account = userAccounts.save(account);
        String expiredToken = "expired-setup-token";
        String expiredHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(expiredToken.getBytes(StandardCharsets.UTF_8)));
        actionTokens.save(new AccountActionToken(account, AccountTokenType.ACCOUNT_SETUP,
                expiredHash, Instant.now().minusSeconds(30)));

        assertEquals(HttpStatus.BAD_REQUEST, http.postForEntity("/auth/setup-account",
                Map.of("token", expiredToken, "newPassword", "Strong!Password2026"), Map.class).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, http.postForEntity("/auth/setup-account",
                Map.of("token", "unknown-setup-token", "newPassword", "Strong!Password2026"), Map.class).getStatusCode());
        UserAccount unchanged = userAccounts.findById(account.getId()).orElseThrow();
        assertTrue(unchanged.isSetupRequired());
        assertTrue(!unchanged.isEmailVerified());
    }

    @Test
    void resendSupersedesOldSetupTokenAndSetupRejectsWeakOrRepeatedSubmissions() throws Exception {
        String email = "resend-setup@example.test";
        ResponseEntity<Map> created = http.postForEntity("/accounts", Map.of(
                "email", email, "displayName", "Resend Setup", "role", "HR"), Map.class);
        assertEquals(HttpStatus.CREATED, created.getStatusCode());
        Long accountId = userAccounts.findByEmailIgnoreCase(email).orElseThrow().getId();
        ArgumentCaptor<String> bodies = ArgumentCaptor.forClass(String.class);
        verify(emailDelivery, times(1)).send(eq(email), anyString(), bodies.capture());
        String oldToken = extractToken(bodies.getAllValues().get(0));

        ResponseEntity<Map> throttled = http.postForEntity("/accounts/{id}/setup-email", null, Map.class, accountId);
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, throttled.getStatusCode());
        Thread.sleep(1100);
        ResponseEntity<Map> resent = http.postForEntity("/accounts/{id}/setup-email", null, Map.class, accountId);
        assertEquals(HttpStatus.OK, resent.getStatusCode());
        assertEquals("SENT", resent.getBody().get("status"));
        ArgumentCaptor<String> resentBodies = ArgumentCaptor.forClass(String.class);
        verify(emailDelivery, times(2)).send(eq(email), anyString(), resentBodies.capture());
        String newToken = extractToken(resentBodies.getAllValues().get(1));
        assertTrue(!oldToken.equals(newToken));
        assertEquals(HttpStatus.BAD_REQUEST, http.postForEntity("/auth/setup-account",
                Map.of("token", oldToken, "newPassword", "Strong!Password2026"), Map.class).getStatusCode());

        assertEquals(HttpStatus.BAD_REQUEST, http.postForEntity("/auth/setup-account",
                Map.of("token", newToken, "newPassword", "weak"), Map.class).getStatusCode());
        assertTrue(userAccounts.findByEmailIgnoreCase(email).orElseThrow().isSetupRequired());
        assertEquals(HttpStatus.OK, http.postForEntity("/auth/setup-account",
                Map.of("token", newToken, "newPassword", "Strong!Password2026"), Map.class).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, http.postForEntity("/auth/setup-account",
                Map.of("token", newToken, "newPassword", "Strong!Password2026"), Map.class).getStatusCode());
        assertTrue(passwordEncoder.matches("Strong!Password2026",
                userAccounts.findByEmailIgnoreCase(email).orElseThrow().getPasswordHash()));
    }

    @Test
    void setupResendRejectsUnauthorizedAndAlreadyActivatedRequests() {
        String email = "activated-setup@example.test";
        http.postForEntity("/accounts", Map.of("email", email, "displayName", "Activated", "role", "HR"), Map.class);
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailDelivery).send(eq(email), anyString(), body.capture());
        String token = extractToken(body.getValue());
        assertEquals(HttpStatus.OK, http.postForEntity("/auth/setup-account",
                Map.of("token", token, "newPassword", "Strong!Password2026"), Map.class).getStatusCode());

        ResponseEntity<Map> activated = http.postForEntity("/accounts/{id}/setup-email", null, Map.class,
                userAccounts.findByEmailIgnoreCase(email).orElseThrow().getId());
        assertEquals(HttpStatus.CONFLICT, activated.getStatusCode());
        assertTrue(String.valueOf(activated.getBody().get("message")).contains("already activated"));

        http.getRestTemplate().getInterceptors().clear();
        ResponseEntity<Map> unauthorized = http.postForEntity("/accounts/{id}/setup-email", null, Map.class,
                userAccounts.findByEmailIgnoreCase(email).orElseThrow().getId());
        assertEquals(HttpStatus.UNAUTHORIZED, unauthorized.getStatusCode());
    }

    @Test
    void employeeAccountProvisioningRequiresTheSelectedEmployeesRegisteredEmail() {
        Employee employee = new Employee();
        employee.setName("Provisioning Example");
        employee.setDepartment("Engineering");
        employee.setFirstName("Provisioning");
        employee.setLastName("Example");
        employee.setEmail("provisioning.example@northstar.example.test");
        employee.setEmploymentStatus(EmploymentStatus.INACTIVE);
        employee = employees.save(employee);
        Map<String, Object> body = Map.of("email", "  PROVISIONING.EXAMPLE@NORTHSTAR.EXAMPLE.TEST  ",
                "displayName", "Provisioning Example", "role", "MANAGER", "employeeId", employee.getId());
        ResponseEntity<Map> created = http.postForEntity("/accounts", body, Map.class);
        assertEquals(HttpStatus.CREATED, created.getStatusCode());
        UserAccount linked = userAccounts.findByEmailIgnoreCase("provisioning.example@northstar.example.test")
                .orElseThrow();
        assertEquals(UserRole.MANAGER, linked.getRole());
        assertEquals(employee.getId(), employees.findByUserAccount_Id(linked.getId()).orElseThrow().getId());
        assertEquals(HttpStatus.CONFLICT, http.postForEntity("/accounts", body, Map.class).getStatusCode());

        Map<String, Object> mismatch = Map.of("email", "someone.else@example.test", "displayName", "Mismatch",
                "role", "EMPLOYEE", "employeeId", employee.getId());
        assertEquals(HttpStatus.BAD_REQUEST, http.postForEntity("/accounts", mismatch, Map.class).getStatusCode());
        assertTrue(userAccounts.findByEmailIgnoreCase("someone.else@example.test").isEmpty());

        LeaveType type = leaveTypes.findAll().get(0);
        LeaveBalance balance = new LeaveBalance();
        balance.setEmployee(employee);
        balance.setLeaveType(type);
        balance.setLeaveYear(2025);
        balance.setEntitled(type.getAnnualAllowance());
        balance.setUsed(0);
        leaveBalances.saveAndFlush(balance);
        LeaveBalance duplicate = new LeaveBalance();
        duplicate.setEmployee(employee);
        duplicate.setLeaveType(type);
        duplicate.setLeaveYear(2025);
        duplicate.setEntitled(type.getAnnualAllowance());
        duplicate.setUsed(0);
        assertThrows(DataIntegrityViolationException.class, () -> leaveBalances.saveAndFlush(duplicate));
    }

    @Test
    void standaloneAdminAndHrAccountsAreAllowedButManagerRequiresAnEmployee() {
        for (UserRole role : List.of(UserRole.ADMIN, UserRole.HR)) {
            String email = "standalone-" + role.name().toLowerCase() + "@example.test";
            ResponseEntity<Map> response = http.postForEntity("/accounts", Map.of(
                    "email", email, "displayName", role.name(), "role", role.name()), Map.class);
            assertEquals(HttpStatus.CREATED, response.getStatusCode());
            assertTrue(userAccounts.findByEmailIgnoreCase(email).isPresent());
            ResponseEntity<Map> duplicate = http.postForEntity("/accounts", Map.of(
                    "email", email, "displayName", role.name(), "role", role.name()), Map.class);
            assertEquals(HttpStatus.CONFLICT, duplicate.getStatusCode());
            assertEquals("An account with this email already exists.", duplicate.getBody().get("message"));
        }
        String managerEmail = "unlinked-manager@example.test";
        ResponseEntity<Map> rejected = http.postForEntity("/accounts", Map.of(
                "email", managerEmail, "displayName", "Unlinked Manager", "role", "MANAGER"), Map.class);
        assertEquals(HttpStatus.BAD_REQUEST, rejected.getStatusCode());
        assertEquals("employeeId", rejected.getBody().get("field"));
        assertTrue(userAccounts.findByEmailIgnoreCase(managerEmail).isEmpty());

        ResponseEntity<Map> existingHr = http.exchange("/accounts/{id}/role", HttpMethod.PATCH,
                new HttpEntity<>(Map.of("role", "MANAGER")), Map.class,
                userAccounts.findByEmailIgnoreCase("standalone-hr@example.test").orElseThrow().getId());
        assertEquals(HttpStatus.BAD_REQUEST, existingHr.getStatusCode());
    }

    @Test
    void provisioningRejectsUnknownEmployeesAndUnauthenticatedRequests() {
        ResponseEntity<Map> invalidEmployee = http.postForEntity("/accounts", Map.of(
                "email", "missing-employee@example.test", "displayName", "Missing", "role", "EMPLOYEE",
                "employeeId", 99999999), Map.class);
        assertEquals(HttpStatus.NOT_FOUND, invalidEmployee.getStatusCode());
        assertTrue(userAccounts.findByEmailIgnoreCase("missing-employee@example.test").isEmpty());

        http.getRestTemplate().getInterceptors().clear();
        ResponseEntity<Map> unauthorized = http.postForEntity("/accounts", Map.of(
                "email", "unauthorized@example.test", "displayName", "Unauthorized", "role", "HR"), Map.class);
        assertEquals(HttpStatus.UNAUTHORIZED, unauthorized.getStatusCode());
        assertTrue(userAccounts.findByEmailIgnoreCase("unauthorized@example.test").isEmpty());
    }

    @Test
    void employeeRoleProvisioningLinksEmployeeInSameOperation() {
        Employee employee = testEmployee("Linked Employee", "linked-employee@example.test");
        ResponseEntity<Map> created = http.postForEntity("/accounts", Map.of(
                "email", employee.getEmail(), "displayName", employee.getName(), "role", "EMPLOYEE",
                "employeeId", employee.getId()), Map.class);
        assertEquals(HttpStatus.CREATED, created.getStatusCode());
        UserAccount account = userAccounts.findByEmailIgnoreCase(employee.getEmail()).orElseThrow();
        assertEquals(employee.getId(), employees.findByUserAccount_Id(account.getId()).orElseThrow().getId());
    }

    @Test
    void linkedAccountCannotBeReassignedToAnotherEmployee() {
        Employee first = testEmployee("First Link", "first-link@example.test");
        Employee second = testEmployee("Second Link", "second-link@example.test");
        ResponseEntity<Map> created = http.postForEntity("/accounts", Map.of(
                "email", first.getEmail(), "displayName", first.getName(), "role", "EMPLOYEE",
                "employeeId", first.getId()), Map.class);
        assertEquals(HttpStatus.CREATED, created.getStatusCode());
        UserAccount account = userAccounts.findByEmailIgnoreCase(first.getEmail()).orElseThrow();

        ResponseEntity<Map> reassigned = http.exchange("/accounts/{id}/employee", HttpMethod.PATCH,
                new HttpEntity<>(Map.of("employeeId", second.getId())), Map.class, account.getId());
        assertEquals(HttpStatus.CONFLICT, reassigned.getStatusCode());
        assertTrue(employees.findByUserAccount_Id(account.getId()).orElseThrow().getId().equals(first.getId()));
        assertTrue(employees.findById(second.getId()).orElseThrow().getUserAccount() == null);
    }

    @Test
    void employeeHierarchyValidatesManagersAndPreservesExistingAssignmentsOnDeactivation() {
        EmployeeResponseDTO manager = http.postForObject("/employees",
                Map.of("name", "Hierarchy Manager", "department", "Operations"), EmployeeResponseDTO.class);
        assertNotNull(manager);
        EmployeeResponseDTO report = http.postForObject("/employees", Map.of(
                "name", "Hierarchy Report", "department", "Operations", "reportingManagerId", manager.id()),
                EmployeeResponseDTO.class);
        assertNotNull(report);
        assertEquals(manager.id(), report.reportingManagerId());

        assertEquals(HttpStatus.OK, http.exchange("/employees/{id}/status", HttpMethod.PATCH,
                new HttpEntity<>(Map.of("status", "INACTIVE")), EmployeeResponseDTO.class, manager.id())
                .getStatusCode());
        ResponseEntity<EmployeeResponseDTO> unrelatedEdit = http.exchange("/employees/{id}", HttpMethod.PUT,
                new HttpEntity<>(Map.of("name", "Updated Report", "department", "Operations",
                        "reportingManagerId", manager.id())), EmployeeResponseDTO.class, report.id());
        assertEquals(HttpStatus.OK, unrelatedEdit.getStatusCode());
        assertEquals(manager.id(), unrelatedEdit.getBody().reportingManagerId());

        ResponseEntity<Map> newAssignment = http.postForEntity("/employees", Map.of(
                "name", "Another Report", "department", "Operations", "reportingManagerId", manager.id()), Map.class);
        assertEquals(HttpStatus.BAD_REQUEST, newAssignment.getStatusCode());
        assertEquals("reportingManagerId", newAssignment.getBody().get("field"));

        ResponseEntity<Map> missingManager = http.postForEntity("/employees", Map.of(
                "name", "Missing Manager Report", "department", "Operations", "reportingManagerId", 99999999), Map.class);
        assertEquals(HttpStatus.NOT_FOUND, missingManager.getStatusCode());
        assertEquals("reportingManagerId", missingManager.getBody().get("field"));

        ResponseEntity<Map> self = http.exchange("/employees/{id}", HttpMethod.PUT,
                new HttpEntity<>(Map.of("name", "Updated Report", "department", "Operations",
                        "reportingManagerId", report.id())), Map.class, report.id());
        assertEquals(HttpStatus.BAD_REQUEST, self.getStatusCode());

        EmployeeResponseDTO cycleA = http.postForObject("/employees",
                Map.of("name", "Cycle A", "department", "Operations"), EmployeeResponseDTO.class);
        EmployeeResponseDTO cycleB = http.postForObject("/employees",
                Map.of("name", "Cycle B", "department", "Operations", "reportingManagerId", cycleA.id()),
                EmployeeResponseDTO.class);
        ResponseEntity<Map> cycle = http.exchange("/employees/{id}", HttpMethod.PUT,
                new HttpEntity<>(Map.of("name", "Cycle A", "department", "Operations",
                        "reportingManagerId", cycleB.id())), Map.class, cycleA.id());
        assertEquals(HttpStatus.BAD_REQUEST, cycle.getStatusCode());
        assertEquals("reportingManagerId", cycle.getBody().get("field"));

        http.getRestTemplate().getInterceptors().clear();
        ResponseEntity<Map> unauthorized = http.exchange("/employees/{id}", HttpMethod.PUT,
                new HttpEntity<>(Map.of("name", "Unauthorized Change", "department", "Operations",
                        "reportingManagerId", cycleB.id())), Map.class, cycleA.id());
        assertEquals(HttpStatus.UNAUTHORIZED, unauthorized.getStatusCode());
    }

    @Test
    void emailVerificationPasswordResetAndMobileOtpAreSingleUseAndRevokeSessions() {
        String email = "verify-flow@example.test", oldPassword = "Temporary!Pass2026", newPassword = "Updated!Pass2026";
        UserAccount account = new UserAccount();
        account.setEmail(email);
        account.setDisplayName("Verification Example");
        account.setPasswordHash(passwordEncoder.encode(oldPassword));
        account.setRole(UserRole.EMPLOYEE);
        account.setEnabled(true);
        account.setEmailVerified(false);
        account.setPhoneNumber("+919111111111");
        account.setMobileVerified(true);
        userAccounts.save(account);
        assertEquals(HttpStatus.FORBIDDEN,
                http.postForEntity("/auth/login", Map.of("email", email, "password", oldPassword), Map.class)
                        .getStatusCode());
        http.postForEntity("/auth/verification/request", Map.of("email", email), Map.class);
        ArgumentCaptor<String> messages = ArgumentCaptor.forClass(String.class);
        verify(emailDelivery, times(1)).send(eq(email), anyString(), messages.capture());
        String verificationToken = extractToken(messages.getValue());
        assertEquals(HttpStatus.OK, http
                .postForEntity("/auth/verify-email", Map.of("token", verificationToken), Map.class).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, http
                .postForEntity("/auth/verify-email", Map.of("token", verificationToken), Map.class).getStatusCode());

        LoginResponse login = http.postForObject("/auth/login", Map.of("email", email, "password", oldPassword),
                LoginResponse.class);
        assertNotNull(login);
        adminToken = login.accessToken();
        clearInvocations(emailDelivery);
        http.postForEntity("/auth/forgot-password", Map.of("email", email), Map.class);
        ArgumentCaptor<String> resetMessage = ArgumentCaptor.forClass(String.class);
        verify(emailDelivery, times(1)).send(eq(email), anyString(), resetMessage.capture());
        String resetToken = extractToken(resetMessage.getValue());
        ResponseEntity<Map> passwordReset = http.postForEntity("/auth/reset-password",
                Map.of("token", resetToken, "newPassword", newPassword), Map.class);
        assertEquals(HttpStatus.OK, passwordReset.getStatusCode(), String.valueOf(passwordReset.getBody()));
        assertEquals(HttpStatus.UNAUTHORIZED, http.getForEntity("/auth/me", Map.class).getStatusCode());
        adminToken = null;
        assertEquals(HttpStatus.BAD_REQUEST, http.postForEntity("/auth/reset-password",
                Map.of("token", resetToken, "newPassword", oldPassword), Map.class).getStatusCode());
        LoginResponse newLogin = http.postForObject("/auth/login", Map.of("email", email, "password", newPassword),
                LoginResponse.class);
        assertNotNull(newLogin);
        adminToken = newLogin.accessToken();

        String phone = "+919876543210";
        assertEquals(HttpStatus.OK,
                http.postForEntity("/profile/mobile-verification/request", Map.of("phoneNumber", phone), Map.class)
                        .getStatusCode());
        UserAccount pendingPhone = userAccounts.findByEmailIgnoreCase(email).orElseThrow();
        assertEquals("+919111111111", pendingPhone.getPhoneNumber());
        assertTrue(pendingPhone.isMobileVerified());
        assertEquals(HttpStatus.TOO_MANY_REQUESTS,
                http.postForEntity("/profile/mobile-verification/request", Map.of("phoneNumber", phone), Map.class)
                        .getStatusCode());
        ArgumentCaptor<String> smsMessage = ArgumentCaptor.forClass(String.class);
        verify(smsDelivery).send(eq(phone), smsMessage.capture());
        Matcher codeMatcher = Pattern.compile("code is (\\d{6})").matcher(smsMessage.getValue());
        assertTrue(codeMatcher.find());
        String otp = codeMatcher.group(1);
        assertEquals(HttpStatus.BAD_REQUEST, http.postForEntity("/profile/mobile-verification/confirm",
                Map.of("code", otp.equals("000000") ? "999999" : "000000"), Map.class).getStatusCode());
        assertEquals(HttpStatus.OK, http
                .postForEntity("/profile/mobile-verification/confirm", Map.of("code", otp), Map.class).getStatusCode());
        UserAccount verifiedPhone = userAccounts.findByEmailIgnoreCase(email).orElseThrow();
        assertEquals(phone, verifiedPhone.getPhoneNumber());
        assertTrue(verifiedPhone.isMobileVerified());
        assertEquals(HttpStatus.BAD_REQUEST, http
                .postForEntity("/profile/mobile-verification/confirm", Map.of("code", otp), Map.class).getStatusCode());
    }

    @Test
    void invalidPasswordDisabledAccountAndExpiredResetTokenAreRejected() throws Exception {
        assertEquals(HttpStatus.UNAUTHORIZED,
                http.postForEntity("/auth/login",
                        Map.of("email", "ems-integration-admin@example.test", "password", "Wrong!Pass2026"), Map.class)
                        .getStatusCode());
        for (int attempt = 0; attempt < 4; attempt++)
            assertEquals(HttpStatus.UNAUTHORIZED,
                    http.postForEntity("/auth/login",
                            Map.of("email", "ems-integration-admin@example.test", "password", "Wrong!Pass2026"),
                            Map.class).getStatusCode());
        assertTrue(userAccounts.findByEmailIgnoreCase("ems-integration-admin@example.test").orElseThrow().isLocked());
        UserAccount disabled = new UserAccount();
        disabled.setEmail("disabled@example.test");
        disabled.setDisplayName("Disabled");
        disabled.setPasswordHash(passwordEncoder.encode("Disabled!Pass2026"));
        disabled.setRole(UserRole.EMPLOYEE);
        disabled.setEnabled(false);
        userAccounts.save(disabled);
        assertEquals(
                HttpStatus.UNAUTHORIZED, http
                        .postForEntity("/auth/login",
                                Map.of("email", disabled.getEmail(), "password", "Disabled!Pass2026"), Map.class)
                        .getStatusCode());
        UserAccount account = new UserAccount();
        account.setEmail("expired-reset@example.test");
        account.setDisplayName("Expired Reset");
        account.setPasswordHash(passwordEncoder.encode("Current!Pass2026"));
        account.setRole(UserRole.EMPLOYEE);
        account.setEnabled(true);
        userAccounts.save(account);
        String raw = "expired-reset-token";
        String hash = HexFormat.of()
                .formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
        actionTokens.save(
                new AccountActionToken(account, AccountTokenType.PASSWORD_RESET, hash, Instant.now().minusSeconds(30)));
        assertEquals(HttpStatus.BAD_REQUEST, http.postForEntity("/auth/reset-password",
                Map.of("token", raw, "newPassword", "Updated!Pass2026"), Map.class).getStatusCode());
        String expiredEmailToken = "expired-email-token";
        String expiredEmailHash = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(expiredEmailToken.getBytes(StandardCharsets.UTF_8)));
        actionTokens.save(new AccountActionToken(account, AccountTokenType.EMAIL_VERIFICATION, expiredEmailHash,
                Instant.now().minusSeconds(30)));
        assertEquals(HttpStatus.BAD_REQUEST, http
                .postForEntity("/auth/verify-email", Map.of("token", expiredEmailToken), Map.class).getStatusCode());

        UserAccount otpAccount = new UserAccount();
        otpAccount.setEmail("expired-otp@example.test");
        otpAccount.setDisplayName("Expired OTP");
        otpAccount.setPasswordHash(passwordEncoder.encode("Mobile!Pass2026"));
        otpAccount.setRole(UserRole.EMPLOYEE);
        otpAccount.setEnabled(true);
        otpAccount.setEmailVerified(true);
        userAccounts.save(otpAccount);
        mobileOtps.save(new MobileOtp(otpAccount, "+919876543210", passwordEncoder.encode("123456"),
                Instant.now().minusSeconds(1), Instant.now().minusSeconds(600)));
        LoginResponse otpLogin = http.postForObject("/auth/login",
                Map.of("email", otpAccount.getEmail(), "password", "Mobile!Pass2026"), LoginResponse.class);
        assertNotNull(otpLogin);
        adminToken = otpLogin.accessToken();
        assertEquals(HttpStatus.BAD_REQUEST,
                http.postForEntity("/profile/mobile-verification/confirm", Map.of("code", "123456"), Map.class)
                        .getStatusCode());
    }

    private String extractToken(String message) {
        Matcher matcher = Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(message);
        assertTrue(matcher.find(), "Expected an action token in the development email");
        return matcher.group(1);
    }

    private Map<String, Object> employeeInput(String name, String email, DepartmentResponse department,
            DesignationResponse designation) {
        return Map.ofEntries(Map.entry("name", name), Map.entry("firstName", name.split(" ")[0]),
                Map.entry("lastName", name.split(" ")[1]), Map.entry("email", email),
                Map.entry("department", department.name()), Map.entry("departmentId", department.id()),
                Map.entry("designation", designation.name()), Map.entry("designationId", designation.id()),
                Map.entry("dateOfJoining", "2026-01-01"), Map.entry("employmentType", "FULL_TIME"),
                Map.entry("employmentStatus", "ACTIVE"));
    }

    private HttpEntity<Void> preflight(String method) {
        HttpHeaders headers = new HttpHeaders();
        headers.setOrigin("http://localhost:5173");
        headers.setAccessControlRequestMethod(HttpMethod.valueOf(method));
        headers.setAccessControlRequestHeaders(java.util.List.of("content-type", "accept"));
        return new HttpEntity<>(headers);
    }

    private HttpHeaders jsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }
}
