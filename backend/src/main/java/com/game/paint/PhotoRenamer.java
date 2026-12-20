package com.game.paint;

import java.io.IOException;
import java.nio.file.*;

public class PhotoRenamer {

    private static final String[] EXTENSIONS = {
            ".png",
            ".jpeg",
            ".jpg",
            ".webp"
    };

    private final Path imageFolder = Paths.get("images");


    public void rename() throws IOException {
        try(DirectoryStream<Path> files = Files.newDirectoryStream(imageFolder)) {
            int number = 1;
            for (Path file : files) {
                if (!Files.isRegularFile(file)) {
                    continue;
                }

                String fileName = file.getFileName().toString();

                if (!isImage(fileName)) {
                    continue;
                }
                String extension = getExtension(fileName);

                Path newPath = imageFolder.resolve("level" + number + extension);

                Files.move(file, newPath);

                number++;
            }
        }
    }

    private boolean isImage(String filename) {
        String lowerCase = filename.toLowerCase();

        for (String extension : EXTENSIONS) {
            if (lowerCase.endsWith(extension)) {
                return true;
            }
        }
        return false;
    }

    private String getExtension(String fileName) {
        int dotIndex = fileName.indexOf('.');
        return fileName.substring(dotIndex);
    }

    public static void main(String[] args) throws IOException {
        PhotoRenamer photoRenamer = new PhotoRenamer();

        photoRenamer.rename();
    }

}
