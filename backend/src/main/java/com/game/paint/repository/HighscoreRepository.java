package com.game.paint.repository;

import com.game.paint.model.Highscore;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HighscoreRepository extends JpaRepository<Highscore, Long> {
    List<Highscore> findTop10ByOrderByScoreDesc();
}
