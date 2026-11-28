package com.tushar.employee_management.auth;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.nio.file.Path;

class ProfileImageStorageTests {
    @TempDir Path temp;

    @Test void storesAndRemovesValidatedImagesInsideConfiguredDirectory() {
        LocalProfileImageStorage storage=new LocalProfileImageStorage(temp.toString(),1024);
        byte[] png={(byte)137,80,78,71,13,10,26,10,0,0,0,0};
        String name=storage.store(new MockMultipartFile("image","profile.png","image/png",png));
        assertTrue(name.matches("[a-f0-9-]+\\.png"));
        assertArrayEquals(png,storage.read(name).bytes());
        storage.delete(name);
        assertThrows(ResponseStatusException.class,()->storage.read(name));
    }

    @Test void rejectsUnsupportedContentTypeMismatchedBytesAndOversizedImages() {
        LocalProfileImageStorage storage=new LocalProfileImageStorage(temp.toString(),8);
        assertThrows(ResponseStatusException.class,()->storage.store(new MockMultipartFile("image","x.gif","image/gif",new byte[]{1,2,3})));
        assertThrows(ResponseStatusException.class,()->storage.store(new MockMultipartFile("image","x.png","image/png",new byte[]{1,2,3})));
        byte[] large={(byte)137,80,78,71,13,10,26,10,0};
        assertThrows(ResponseStatusException.class,()->storage.store(new MockMultipartFile("image","x.png","image/png",large)));
    }
}
