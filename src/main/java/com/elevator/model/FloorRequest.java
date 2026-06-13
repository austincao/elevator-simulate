package com.elevator.model;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

public final class FloorRequest {
    private static final AtomicLong ID_SEQ = new AtomicLong();

    private final long id;
    private final int floor;
    private final RequestType type;
    private final long createdAtTick;

    public FloorRequest(int floor, RequestType type, long createdAtTick) {
        this(ID_SEQ.incrementAndGet(), floor, type, createdAtTick);
    }

    FloorRequest(long id, int floor, RequestType type, long createdAtTick) {
        if (floor < 1) {
            throw new IllegalArgumentException("floor must be >= 1");
        }
        this.id = id;
        this.floor = floor;
        this.type = Objects.requireNonNull(type);
        this.createdAtTick = createdAtTick;
    }

    public long id() {
        return id;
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

    public boolean isHallCall() {
        return type == RequestType.HALL_UP || type == RequestType.HALL_DOWN;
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
        return id == that.id;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(id);
    }

    @Override
    public String toString() {
        return type + "@" + floor + "#" + id;
    }
}
