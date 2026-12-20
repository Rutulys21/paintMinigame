package com.game.paint.dto;

import com.game.paint.model.Position;

import java.util.Set;

public record LevelResponseDto(int level, int width, int height, Position startingPosition, Set<Position> obstacles, String imageName) {

}
