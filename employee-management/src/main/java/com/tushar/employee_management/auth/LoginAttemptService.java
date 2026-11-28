package com.tushar.employee_management.auth;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
@Service
public class LoginAttemptService {
    private final UserAccountRepository accounts;
    public LoginAttemptService(UserAccountRepository accounts){this.accounts=accounts;}
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void failed(String email){accounts.findByEmailIgnoreCase(email.trim().toLowerCase(Locale.ROOT)).ifPresent(account->{account.recordFailedLogin();accounts.save(account);});}
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void succeeded(Long id){accounts.findById(id).ifPresent(account->{account.clearFailedLogins();accounts.save(account);});}
}
