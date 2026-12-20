package com.game.paint.service;

import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;


import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
public class PhotoService {

    private static final String[] EXTENSIONS = {
            ".png",
            ".jpeg",
            ".jpg",
            ".webp"
    };

    private final Path imageFolder = Paths.get("images");

    public Resource getImage(String imageName) {
        try {

            for(String extension : EXTENSIONS) {
                Path image = imageFolder.resolve(imageName + extension);

                if(Files.exists(image)) {
                    return new UrlResource(image.toUri());
                }
            }

            return null;

        } catch (MalformedURLException e) {
            throw new RuntimeException(e);
        }
    }
}
