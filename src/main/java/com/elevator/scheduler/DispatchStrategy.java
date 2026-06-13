package com.elevator.scheduler;

import com.elevator.model.Elevator;
import com.elevator.model.FloorRequest;

import java.util.List;
import java.util.Optional;

public interface DispatchStrategy {
    Optional<Elevator> select(List<Elevator> elevators, FloorRequest request);
}
