package com.elevator;

import com.elevator.model.Elevator;
import com.elevator.model.FloorRequest;
import com.elevator.model.RequestType;
import com.elevator.scheduler.CostBasedDispatcher;
import com.elevator.scheduler.GlobalCoordinator;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GlobalCoordinatorTest {

    @Test
    void migratesHallCallWhenOriginalElevatorBecomesMuchBusier() {
        Elevator e1 = new Elevator(1, 1, 20, 3, 2);
        Elevator e2 = new Elevator(2, 1, 20, 11, 2);
        FloorRequest request = new FloorRequest(10, RequestType.HALL_UP, 0);

        GlobalCoordinator coordinator = new GlobalCoordinator(new CostBasedDispatcher(), 5);
        coordinator.assign(request, e1);

        e1.addStop(new FloorRequest(4, RequestType.HALL_UP, 1));
        e1.addStop(new FloorRequest(5, RequestType.HALL_UP, 2));
        e1.addStop(new FloorRequest(6, RequestType.HALL_UP, 3));
        e1.addStop(new FloorRequest(7, RequestType.HALL_UP, 4));
        e1.addStop(new FloorRequest(8, RequestType.HALL_UP, 5));
        e1.addStop(new FloorRequest(9, RequestType.HALL_UP, 6));

        int migrated = coordinator.reoptimize(List.of(e1, e2), 10);

        assertEquals(1, migrated);
        assertFalse(e1.hasStopFor(request));
        assertTrue(e2.hasStopFor(request));
    }

    @Test
    void doesNotMigrateWhenElevatorIsCommittedToServe() {
        Elevator e1 = new Elevator(1, 1, 20, 3, 2);
        Elevator e2 = new Elevator(2, 1, 20, 18, 2);
        FloorRequest request = new FloorRequest(5, RequestType.HALL_UP, 0);

        GlobalCoordinator coordinator = new GlobalCoordinator(new CostBasedDispatcher(), 1);
        coordinator.assign(request, e1);
        e1.tick();

        assertTrue(e1.isCommittedToServe(request));

        int migrated = coordinator.reoptimize(List.of(e1, e2), 2);

        assertEquals(0, migrated);
        assertTrue(e1.hasStopFor(request));
    }
}
