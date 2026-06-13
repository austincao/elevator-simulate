package com.elevator;

import com.elevator.system.Building;
import com.elevator.system.ElevatorController;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ElevatorControllerTest {

    @Test
    void fourElevatorsDispatchAndCompleteRequests() {
        Building building = new Building("Test", 1, 10, 4, 1);
        ElevatorController controller = new ElevatorController(building);

        controller.hallUp(2);
        controller.hallUp(4);
        controller.hallDown(8);
        controller.hallDown(6);

        controller.runUntilIdle(400);

        boolean allIdle = building.elevators().stream()
                .allMatch(e -> !e.hasPendingStops());
        assertTrue(allIdle);
    }
}
