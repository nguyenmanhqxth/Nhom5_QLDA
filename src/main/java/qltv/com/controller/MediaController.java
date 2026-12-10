package qltv.com.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import qltv.com.service.R2StorageService;

import java.time.Duration;

@RestController
public class MediaController {

    private final R2StorageService r2StorageService;

    public MediaController(R2StorageService r2StorageService) {
        this.r2StorageService = r2StorageService;
    }

    @GetMapping("/media/{*key}")
    public ResponseEntity<byte[]> serveMedia(@PathVariable("key") String key) {
        return r2StorageService.downloadByKey(key)
            .map(stored -> ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(stored.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .body(stored.data()))
            .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
