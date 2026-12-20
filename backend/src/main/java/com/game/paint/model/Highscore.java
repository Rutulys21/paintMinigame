package com.game.paint.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@AllArgsConstructor
@Table(name="highscores")
@NoArgsConstructor
public class Highscore {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String playerName;

    @Column(nullable = false)
    private Integer score;

    @Column(nullable = false)
    private Integer levelReached;

    @Column(nullable = false)
    private Integer timeTakenSeconds;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

}
