package com.game.paint.model;

import java.util.List;
import java.util.Set;

public record Level(
        int width,
        int height,
        Position start,
        Set<Position> obstacles,
        List<Direction> path
) {}
