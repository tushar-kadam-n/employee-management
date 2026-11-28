package com.tushar.employee_management.auth;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProfileImageService {
    public record Image(byte[] bytes,String contentType) {}
    private final UserAccountRepository accounts;
    private final ProfileImageStorage storage;
    public ProfileImageService(UserAccountRepository accounts,ProfileImageStorage storage){this.accounts=accounts;this.storage=storage;}
    @Transactional public String upload(String email,MultipartFile file){UserAccount account=find(email);String filename=storage.store(file);String old=account.getProfileImagePath();account.setProfileImagePath(filename);storage.delete(old);return "/profile/image";}
    @Transactional(readOnly=true) public Image read(String email){String filename=find(email).getProfileImagePath();var stored=storage.read(filename);return new Image(stored.bytes(),stored.contentType());}
    @Transactional public void remove(String email){UserAccount account=find(email);storage.delete(account.getProfileImagePath());account.setProfileImagePath(null);}
    private UserAccount find(String email){return accounts.findByEmailIgnoreCase(email).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED));}
}
