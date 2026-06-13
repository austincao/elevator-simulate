package com.elevator;

import com.elevator.model.Elevator;
import com.elevator.model.FloorRequest;
import com.elevator.model.RequestType;
import com.elevator.scheduler.CostBasedDispatcher;
import com.elevator.scheduler.DispatchObjective;
import com.elevator.scheduler.DispatchWeights;
import com.elevator.scheduler.GlobalCoordinator;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

        Optional<Elevator> selected = dispatcher.select(elevators, request, 0);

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

        Optional<Elevator> selected = dispatcher.select(List.of(e1, e2), request, 1);

        assertTrue(selected.isPresent());
        assertEquals(2, selected.get().id());
    }

    @Test
    void energySavingModePenalizesBusyElevatorMoreThanPassengerFirst() {
        Elevator idle = new Elevator(1, 1, 20, 2, 2);
        Elevator busy = new Elevator(2, 1, 20, 4, 2);
        busy.addStop(new FloorRequest(6, RequestType.HALL_UP, 0));
        busy.addStop(new FloorRequest(7, RequestType.HALL_UP, 0));
        busy.addStop(new FloorRequest(9, RequestType.HALL_UP, 0));

        FloorRequest request = new FloorRequest(8, RequestType.HALL_UP, 5);

        CostBasedDispatcher passengerFirst = new CostBasedDispatcher(DispatchObjective.PASSENGER_FIRST);
        CostBasedDispatcher energySaving = new CostBasedDispatcher(DispatchObjective.ENERGY_SAVING);

        int idleCostPassenger = passengerFirst.costOf(idle, request, 5);
        int busyCostPassenger = passengerFirst.costOf(busy, request, 5);
        int idleCostEnergy = energySaving.costOf(idle, request, 5);
        int busyCostEnergy = energySaving.costOf(busy, request, 5);

        assertTrue(busyCostEnergy - idleCostEnergy > busyCostPassenger - idleCostPassenger);
    }

    @Test
    void longWaitingRequestIncreasesCostPressure() {
        Elevator elevator = new Elevator(1, 1, 20, 1, 2);
        FloorRequest fresh = new FloorRequest(5, RequestType.HALL_UP, 100);
        FloorRequest stale = new FloorRequest(5, RequestType.HALL_UP, 0);

        DispatchWeights weights = DispatchWeights.passengerFirst();
        int freshCost = elevator.estimateServiceCost(fresh).weightedTotal(weights, 0);
        int staleCost = elevator.estimateServiceCost(stale).weightedTotal(weights, 100);

        assertTrue(staleCost > freshCost);
    }
}
