package com.tushar.employee_management.auth;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/profile")
@PreAuthorize("isAuthenticated()")
public class ProfileController {
    private final AuthService authService;
    private final MobileVerificationService mobileVerification;
    private final ProfileImageService profileImages;
    private final SecurityAuditService audit;

    public ProfileController(AuthService authService, MobileVerificationService mobileVerification, ProfileImageService profileImages, SecurityAuditService audit) { this.authService = authService; this.mobileVerification = mobileVerification; this.profileImages = profileImages; this.audit = audit; }

    @GetMapping
    public CurrentUserResponse get(@AuthenticationPrincipal Jwt jwt) { return authService.current(jwt.getSubject()); }

    @PutMapping
    public CurrentUserResponse update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ProfileUpdateRequest request) {
        return authService.updateProfile(jwt.getSubject(), request);
    }

    @org.springframework.web.bind.annotation.PostMapping("/mobile-verification/request")
    public Map<String,String> requestMobileVerification(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody MobileNumberRequest request) {
        mobileVerification.request(jwt.getSubject(), request.phoneNumber());
        return Map.of("message", "A verification code was sent if SMS delivery is configured.");
    }

    @org.springframework.web.bind.annotation.PostMapping("/mobile-verification/confirm")
    public Map<String,String> confirmMobileVerification(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody OtpConfirmRequest request) {
        if (!mobileVerification.verify(jwt.getSubject(), request.code())) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "The verification code is incorrect.");
        return Map.of("message", "Mobile number verified.");
    }

    @org.springframework.web.bind.annotation.PostMapping(value="/image", consumes=org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String,String> uploadImage(@AuthenticationPrincipal Jwt jwt, @org.springframework.web.bind.annotation.RequestParam("image") MultipartFile image) {
        String url = profileImages.upload(jwt.getSubject(), image);
        audit.record("PROFILE_IMAGE_UPDATED", jwt.getSubject(), "self");
        return Map.of("profileImageUrl", url);
    }

    @org.springframework.web.bind.annotation.GetMapping("/image")
    public ResponseEntity<byte[]> getImage(@AuthenticationPrincipal Jwt jwt) {
        ProfileImageService.Image image=profileImages.read(jwt.getSubject());
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(image.contentType())).cacheControl(CacheControl.noCache().cachePrivate()).body(image.bytes());
    }

    @org.springframework.web.bind.annotation.DeleteMapping("/image")
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void deleteImage(@AuthenticationPrincipal Jwt jwt) { profileImages.remove(jwt.getSubject()); audit.record("PROFILE_IMAGE_REMOVED", jwt.getSubject(), "self"); }
}
