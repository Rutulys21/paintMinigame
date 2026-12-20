package com.game.paint.service;

import com.game.paint.model.Level;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;


import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
@RequiredArgsConstructor
public class LevelLoaderService {
    private final LevelGenerationService generator;
    private final ObjectMapper objectMapper;

    private final static Path LEVEL_FOLDER = Paths.get("levels");

    public Level loadLevel(int levelNumber) {
        Path levelFile = LEVEL_FOLDER.resolve("level_" + levelNumber + ".json");

        if (Files.exists(levelFile)) {
            return objectMapper.readValue(levelFile.toFile(), Level.class);
        }

        Level level = generator.generateLevel(levelNumber);

        if(level != null) {
            saveLevelToFile(levelFile, level);
        }
        return level;
    }

    private void saveLevelToFile(Path levelFile, Level level) {
       try {
           Files.createDirectories(LEVEL_FOLDER);

           objectMapper.writerWithDefaultPrettyPrinter().writeValue(levelFile.toFile(), level);
       } catch (IOException e) {
           throw new RuntimeException("Nepavyko išsaugoti lygio.", e);
       }
    }
}
