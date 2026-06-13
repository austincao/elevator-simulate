package com.elevator.system;

import com.elevator.model.Elevator;
import com.elevator.model.FloorRequest;
import com.elevator.model.RequestType;
import com.elevator.scheduler.CostBasedDispatcher;
import com.elevator.scheduler.DispatchStrategy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 楼宇电梯群控：接收厅外/轿内呼叫，调度 4 梯，并驱动仿真步进。
 */
public class ElevatorController {
    private final Building building;
    private final DispatchStrategy dispatcher;
    private final List<FloorRequest> pendingHallRequests = new ArrayList<>();
    private long tick;

    public ElevatorController(Building building) {
        this(building, new CostBasedDispatcher());
    }

    public ElevatorController(Building building, DispatchStrategy dispatcher) {
        this.building = building;
        this.dispatcher = dispatcher;
    }

    public Building building() {
        return building;
    }

    public long tick() {
        return tick;
    }

    /** 厅外上行呼叫 */
    public Optional<Integer> hallUp(int floor) {
        return dispatch(new FloorRequest(floor, RequestType.HALL_UP, tick));
    }

    /** 厅外下行呼叫 */
    public Optional<Integer> hallDown(int floor) {
        return dispatch(new FloorRequest(floor, RequestType.HALL_DOWN, tick));
    }

    /** 轿厢内按键（已知电梯 id） */
    public void carCall(int elevatorId, int floor) {
        Elevator elevator = findElevator(elevatorId);
        elevator.addStop(new FloorRequest(floor, RequestType.CAR_CALL, tick));
    }

    private Optional<Integer> dispatch(FloorRequest request) {
        validateFloor(request.floor());
        Optional<Elevator> selected = dispatcher.select(building.elevators(), request);
        if (selected.isEmpty()) {
            pendingHallRequests.add(request);
            return Optional.empty();
        }
        selected.get().addStop(request);
        return Optional.of(selected.get().id());
    }

    /** 推进系统一个时间步：先尝试分配积压厅外呼叫，再让所有电梯 tick */
    public void step() {
        retryPending();
        for (Elevator elevator : building.elevators()) {
            elevator.tick();
        }
        tick++;
    }

    public void runUntilIdle(int maxTicks) {
        for (int i = 0; i < maxTicks; i++) {
            boolean busy = !pendingHallRequests.isEmpty()
                    || building.elevators().stream().anyMatch(Elevator::hasPendingStops)
                    || building.elevators().stream().anyMatch(e -> e.state() != com.elevator.model.ElevatorState.IDLE);
            if (!busy) {
                return;
            }
            step();
        }
    }

    private void retryPending() {
        List<FloorRequest> stillPending = new ArrayList<>();
        for (FloorRequest request : pendingHallRequests) {
            Optional<Elevator> selected = dispatcher.select(building.elevators(), request);
            if (selected.isPresent()) {
                selected.get().addStop(request);
            } else {
                stillPending.add(request);
            }
        }
        pendingHallRequests.clear();
        pendingHallRequests.addAll(stillPending);
    }

    private Elevator findElevator(int id) {
        return building.elevators().stream()
                .filter(e -> e.id() == id)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("elevator not found: " + id));
    }

    private void validateFloor(int floor) {
        if (floor < building.minFloor() || floor > building.maxFloor()) {
            throw new IllegalArgumentException("floor out of range: " + floor);
        }
    }

    public List<String> snapshot() {
        List<String> lines = new ArrayList<>();
        lines.add("tick=" + tick);
        for (Elevator e : building.elevators()) {
            lines.add(e.toString());
        }
        if (!pendingHallRequests.isEmpty()) {
            lines.add("pendingHall=" + pendingHallRequests);
        }
        return lines;
    }
}
