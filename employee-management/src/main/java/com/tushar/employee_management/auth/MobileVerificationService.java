package com.tushar.employee_management.auth;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.tushar.employee_management.employee.EmployeeRepository;
import com.tushar.employee_management.notification.SmsDelivery;

@Service
public class MobileVerificationService {
    private final UserAccountRepository accounts; private final MobileOtpRepository otps; private final EmployeeRepository employees;
    private final PasswordEncoder encoder; private final SmsDelivery sms; private final SecureRandom random=new SecureRandom();
    private final long ttlSeconds; private final long cooldownSeconds;
    public MobileVerificationService(UserAccountRepository accounts,MobileOtpRepository otps,EmployeeRepository employees,PasswordEncoder encoder,SmsDelivery sms,
            @Value("${app.security.mobile-otp.ttl-seconds:300}") long ttlSeconds,@Value("${app.security.mobile-otp.cooldown-seconds:60}") long cooldownSeconds){this.accounts=accounts;this.otps=otps;this.employees=employees;this.encoder=encoder;this.sms=sms;this.ttlSeconds=ttlSeconds;this.cooldownSeconds=cooldownSeconds;}
    @Transactional public void request(String email,String phone){
        String normalized=phone==null?"":phone.trim(); if(!normalized.matches("\\+?[0-9]{8,15}")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Enter a valid phone number including country code when needed.");
        UserAccount account=account(email); Instant now=Instant.now(); MobileOtp otp=otps.findByAccount_Id(account.getId()).orElse(null);
        if(otp!=null&&otp.getRequestedAt().plusSeconds(cooldownSeconds).isAfter(now)) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Wait before requesting another verification code.");
        String code=String.format(Locale.ROOT,"%06d",random.nextInt(1_000_000)); String hash=encoder.encode(code);
        if(otp==null) otp=new MobileOtp(account,normalized,hash,now.plusSeconds(ttlSeconds),now); else otp.replace(normalized,hash,now.plusSeconds(ttlSeconds),now);
        otps.save(otp); account.setPhoneNumber(normalized); account.setMobileVerified(false);
        employees.findByUserAccount_Id(account.getId()).ifPresent(employee->employee.setPhoneNumber(normalized));
        sms.send(normalized,"Your Employee Management verification code is "+code+". It expires in 5 minutes.");
    }
    @Transactional public boolean verify(String email,String code){
        UserAccount account=account(email); MobileOtp otp=otps.findByAccount_Id(account.getId()).orElseThrow(()->new ResponseStatusException(HttpStatus.BAD_REQUEST,"Request a verification code first."));
        Instant now=Instant.now(); if(otp.getConsumedAt()!=null||!otp.getExpiresAt().isAfter(now)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"The verification code is expired or already used.");
        if(otp.getAttempts()>=5) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Too many incorrect codes. Request a new code later.");
        if(code==null||!encoder.matches(code.trim(),otp.getCodeHash())){otp.failedAttempt();return false;}
        otp.consume(now); account.setMobileVerified(true);return true;
    }
    private UserAccount account(String email){return accounts.findByEmailIgnoreCase(email).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED));}
}
