package com.elevator.scheduler;

import com.elevator.model.Elevator;
import com.elevator.model.FloorRequest;

import java.util.List;
import java.util.Optional;

public interface DispatchStrategy {
    default Optional<Elevator> select(List<Elevator> elevators, FloorRequest request) {
        return select(elevators, request, 0);
    }

    Optional<Elevator> select(List<Elevator> elevators, FloorRequest request, long currentTick);
}
