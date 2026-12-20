package com.game.paint.service;

import com.game.paint.dto.HighscoreRequestDto;
import com.game.paint.model.Highscore;
import com.game.paint.repository.HighscoreRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class HighscoreService {

    private final HighscoreRepository highscoreRepository;

    public HighscoreService(HighscoreRepository highscoreRepository) {
        this.highscoreRepository = highscoreRepository;
    }

    public Highscore saveHighscore(HighscoreRequestDto dto) {
        Highscore highscore = new Highscore();
        highscore.setPlayerName(dto.getPlayerName());
        highscore.setScore(dto.getScore());
        highscore.setLevelReached(dto.getLevelReached());
        highscore.setTimeTakenSeconds(dto.getTimeTakenSeconds());
        highscore.setCreatedAt(LocalDateTime.now());

        return highscoreRepository.save(highscore);
    }

    public List<Highscore> getTopHighScores() {
        return highscoreRepository.findTop10ByOrderByScoreDesc();
    }
}
