package com.tushar.employee_management.auth;

import org.springframework.web.multipart.MultipartFile;

public interface ProfileImageStorage {
    record StoredImage(String filename, byte[] bytes, String contentType) {}
    String store(MultipartFile file);
    StoredImage read(String filename);
    void delete(String filename);
}
