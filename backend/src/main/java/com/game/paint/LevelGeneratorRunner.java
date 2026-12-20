package com.game.paint;

import com.game.paint.model.Level;
import com.game.paint.service.LevelGenerationService;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class LevelGeneratorRunner {

    private static final int MAX_LEVEL = 100;
    private static final Path LEVEL_FOLDER = Paths.get("levels");

    public static void main(String[] args) throws Exception {
        LevelGenerationService generator = new LevelGenerationService();
        ObjectMapper mapper = new ObjectMapper();

        Files.createDirectories(LEVEL_FOLDER);

        for (int i = 1; i <= MAX_LEVEL; i++) {
            System.out.println("Generating level " + i + "...");
            Level level = generator.generateLevel(i);
            Path file = LEVEL_FOLDER.resolve("level_" + i + ".json");
            mapper.writerWithDefaultPrettyPrinter().writeValue(file.toFile(), level);
            System.out.println("  -> saved to " + file);
        }
        System.out.println("Done.");
    }
}