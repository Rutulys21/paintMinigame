package com.game.paint.controller;

import com.game.paint.dto.LevelResponseDto;
import com.game.paint.model.Level;
import com.game.paint.service.LevelLoaderService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/game")
@CrossOrigin(origins = "http://localhost:5173")
public class GameController {
    private final LevelLoaderService levelLoaderService;

    public GameController(LevelLoaderService levelLoaderService) {
        this.levelLoaderService = levelLoaderService;
    }


    @GetMapping("/level/{levelNumber}")
    public LevelResponseDto getLevel(@PathVariable int levelNumber) {
        Level level = levelLoaderService.loadLevel(levelNumber);

        return new LevelResponseDto(levelNumber, level.width(), level.height(), level.start(), level.obstacles(), "level" + levelNumber);
    }

}
