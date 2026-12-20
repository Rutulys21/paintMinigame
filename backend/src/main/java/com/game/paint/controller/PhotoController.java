package com.game.paint.controller;

import com.game.paint.service.PhotoService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.nio.file.Files;

@RestController
@RequestMapping("/api/images")
public class PhotoController {
    private final PhotoService photoService;


    public PhotoController(PhotoService photoService) {
        this.photoService = photoService;
    }

    @GetMapping("/{imageName}")
    public ResponseEntity<Resource> getImage(@PathVariable String imageName) throws IOException {
        Resource resource = photoService.getImage(imageName);

        if(resource == null) return ResponseEntity.notFound().build();

        String contentType = Files.probeContentType(resource.getFile().toPath());

        return ResponseEntity.ok().contentType(MediaType.parseMediaType(contentType)).body(resource);


    }
}
