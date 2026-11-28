package com.tushar.employee_management.auth;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
public interface MobileOtpRepository extends JpaRepository<MobileOtp,Long>{ Optional<MobileOtp> findByAccount_Id(Long accountId); }
