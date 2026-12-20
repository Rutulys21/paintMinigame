package com.game.paint.dto;


import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class HighscoreRequestDto {

    @NotBlank(message = "Name cannot be empty")
    @Size(max = 20, message = "Name cannot be longer than 20 characters")
    private String playerName;

    @NotNull
    private Integer score;

    @NotNull
    private Integer levelReached;

    @NotNull
    private Integer timeTakenSeconds;

}
