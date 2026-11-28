package com.tushar.employee_management.auth;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Component
public class LocalProfileImageStorage implements ProfileImageStorage {
    private final Path root;
    private final long maxBytes;
    public LocalProfileImageStorage(@Value("${app.storage.profile-images:./uploads/profile-images}") String directory,
            @Value("${app.storage.profile-images.max-bytes:5242880}") long maxBytes) {
        this.root=Path.of(directory).toAbsolutePath().normalize();this.maxBytes=maxBytes;
    }
    @Override public String store(MultipartFile file) {
        if(file==null||file.isEmpty()||file.getSize()>maxBytes)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose an image smaller than 5 MB.");
        String type=file.getContentType();
        String extension=switch(type==null?"":type.toLowerCase()){case "image/jpeg"->"jpg";case "image/png"->"png";case "image/webp"->"webp";default->throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Use a JPG, PNG, or WEBP image.");};
        try{byte[] content=file.getBytes();if(!matchesType(content,extension))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"The uploaded file does not match its image type.");Files.createDirectories(root);String filename=UUID.randomUUID()+"."+extension;Path destination=root.resolve(filename).normalize();if(!destination.startsWith(root))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid image path.");Files.write(destination,content);return filename;}
        catch(IOException exception){throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,"Unable to save the profile image.");}
    }
    @Override public StoredImage read(String filename){
        if(filename==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Profile image not found.");
        try{Path file=root.resolve(filename).normalize();if(!file.startsWith(root)||!Files.isRegularFile(file))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Profile image not found.");String type=filename.endsWith(".png")?"image/png":filename.endsWith(".webp")?"image/webp":"image/jpeg";return new StoredImage(filename,Files.readAllBytes(file),type);}
        catch(IOException exception){throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,"Unable to read the profile image.");}
    }
    @Override public void delete(String filename){if(filename==null)return;try{Path file=root.resolve(filename).normalize();if(file.startsWith(root))Files.deleteIfExists(file);}catch(IOException ignored){}}
    private boolean matchesType(byte[] b,String ext){return switch(ext){case "jpg"->b.length>3&&(b[0]&255)==255&&(b[1]&255)==216&&(b[2]&255)==255;case "png"->b.length>8&&(b[0]&255)==137&&b[1]==80&&b[2]==78&&b[3]==71;case "webp"->b.length>12&&b[0]=='R'&&b[1]=='I'&&b[2]=='F'&&b[3]=='F'&&b[8]=='W'&&b[9]=='E'&&b[10]=='B'&&b[11]=='P';default->false;};}
}
