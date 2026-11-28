package com.tushar.employee_management.auth;
import java.time.Instant;
import jakarta.persistence.*;
@Entity @Table(name="mobile_otp", uniqueConstraints=@UniqueConstraint(columnNames="account_id"))
public class MobileOtp {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @OneToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="account_id", nullable=false, unique=true) private UserAccount account;
    @Column(nullable=false,length=40) private String phoneNumber;
    @Column(nullable=false,length=100) private String codeHash;
    @Column(nullable=false) private Instant expiresAt;
    @Column(nullable=false) private Instant requestedAt;
    @Column(nullable=false) private int attempts;
    private Instant consumedAt;
    protected MobileOtp() {}
    public MobileOtp(UserAccount account, String phoneNumber, String codeHash, Instant expiresAt, Instant requestedAt) { this.account=account;this.phoneNumber=phoneNumber;this.codeHash=codeHash;this.expiresAt=expiresAt;this.requestedAt=requestedAt; }
    public String getPhoneNumber(){return phoneNumber;} public String getCodeHash(){return codeHash;} public Instant getExpiresAt(){return expiresAt;} public Instant getRequestedAt(){return requestedAt;} public int getAttempts(){return attempts;} public Instant getConsumedAt(){return consumedAt;}
    public void replace(String phone,String hash,Instant expires,Instant requested){phoneNumber=phone;codeHash=hash;expiresAt=expires;requestedAt=requested;attempts=0;consumedAt=null;}
    public void failedAttempt(){attempts++;} public void consume(Instant now){consumedAt=now;}
}
