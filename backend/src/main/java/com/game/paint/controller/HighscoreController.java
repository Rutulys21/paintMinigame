package com.game.paint.controller;

import com.game.paint.dto.HighscoreRequestDto;
import com.game.paint.model.Highscore;
import com.game.paint.service.HighscoreService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/highscores")
@CrossOrigin(origins = "http://localhost:5173") // Vite default portas
public class HighscoreController {

    private final HighscoreService highscoreService;

    public HighscoreController(HighscoreService highscoreService) {
        this.highscoreService = highscoreService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Highscore createHighscore(@Valid @RequestBody HighscoreRequestDto dto) {
        return highscoreService.saveHighscore(dto);
    }

    @GetMapping("/top")
    public List<Highscore> getTopHighscore() {
        return highscoreService.getTopHighScores();
    }
}
