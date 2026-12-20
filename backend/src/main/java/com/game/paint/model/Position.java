package com.game.paint.model;

public record Position(int x, int y) {
    public Position move(Direction dir) {
        return new Position(x + dir.dx, y + dir.dy);
    }

    public boolean isInBounds(int width, int height) {
        return x >= 0 && x < width && y >= 0 && y < height;
    }
}
