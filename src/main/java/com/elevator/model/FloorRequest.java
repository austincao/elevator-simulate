package com.elevator.model;

import java.util.Objects;

public final class FloorRequest {
    private final int floor;
    private final RequestType type;
    private final long createdAtTick;

    public FloorRequest(int floor, RequestType type, long createdAtTick) {
        if (floor < 1) {
            throw new IllegalArgumentException("floor must be >= 1");
        }
        this.floor = floor;
        this.type = Objects.requireNonNull(type);
        this.createdAtTick = createdAtTick;
    }

    public int floor() {
        return floor;
    }

    public RequestType type() {
        return type;
    }

    public long createdAtTick() {
        return createdAtTick;
    }

    public Direction hallDirection() {
        return switch (type) {
            case HALL_UP -> Direction.UP;
            case HALL_DOWN -> Direction.DOWN;
            case CAR_CALL -> Direction.IDLE;
        };
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof FloorRequest that)) {
            return false;
        }
        return floor == that.floor && type == that.type;
    }

    @Override
    public int hashCode() {
        return Objects.hash(floor, type);
    }

    @Override
    public String toString() {
        return type + "@" + floor;
    }
}
