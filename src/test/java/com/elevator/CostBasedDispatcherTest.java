package com.elevator;

import com.elevator.model.Elevator;
import com.elevator.model.FloorRequest;
import com.elevator.model.RequestType;
import com.elevator.scheduler.CostBasedDispatcher;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CostBasedDispatcherTest {

    @Test
    void selectsNearestIdleElevator() {
        List<Elevator> elevators = List.of(
                new Elevator(1, 1, 20, 1, 2),
                new Elevator(2, 1, 20, 10, 2),
                new Elevator(3, 1, 20, 15, 2),
                new Elevator(4, 1, 20, 19, 2)
        );
        CostBasedDispatcher dispatcher = new CostBasedDispatcher();
        FloorRequest request = new FloorRequest(5, RequestType.HALL_UP, 0);

        Optional<Elevator> selected = dispatcher.select(elevators, request);

        assertTrue(selected.isPresent());
        assertEquals(1, selected.get().id());
    }

    @Test
    void prefersElevatorAlreadyMovingTowardRequest() {
        Elevator e1 = new Elevator(1, 1, 20, 3, 2);
        Elevator e2 = new Elevator(2, 1, 20, 8, 2);
        e2.addStop(new FloorRequest(12, RequestType.HALL_UP, 0));

        CostBasedDispatcher dispatcher = new CostBasedDispatcher();
        FloorRequest request = new FloorRequest(10, RequestType.HALL_UP, 1);

        Optional<Elevator> selected = dispatcher.select(List.of(e1, e2), request);

        assertTrue(selected.isPresent());
        assertEquals(2, selected.get().id());
    }
}
