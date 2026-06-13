package com.elevator.model;

public enum Direction {
    UP,
    DOWN,
    IDLE;

    public Direction opposite() {
        return switch (this) {
            case UP -> DOWN;
            case DOWN -> UP;
            case IDLE -> IDLE;
        };
    }
}
