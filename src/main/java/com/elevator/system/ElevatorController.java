package com.elevator.system;

import com.elevator.model.Elevator;
import com.elevator.model.FloorRequest;
import com.elevator.model.RequestType;
import com.elevator.scheduler.CostBasedDispatcher;
import com.elevator.scheduler.DispatchObjective;
import com.elevator.scheduler.DispatchStrategy;
import com.elevator.scheduler.GlobalCoordinator;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 楼宇电梯群控：接收厅外/轿内呼叫，多目标调度，全局重优化与呼叫迁移。
 */
public class ElevatorController {
    private final Building building;
    private final GlobalCoordinator coordinator;
    private final List<FloorRequest> pendingHallRequests = new ArrayList<>();
    private long tick;
    private int lastMigrationCount;

    public ElevatorController(Building building) {
        this(building, DispatchObjective.PASSENGER_FIRST);
    }

    public ElevatorController(Building building, DispatchObjective objective) {
        this(building, new CostBasedDispatcher(objective));
    }

    public ElevatorController(Building building, DispatchStrategy dispatcher) {
        this.building = building;
        this.coordinator = new GlobalCoordinator(dispatcher);
    }

    public Building building() {
        return building;
    }

    public long tick() {
        return tick;
    }

    public int lastMigrationCount() {
        return lastMigrationCount;
    }

    public GlobalCoordinator coordinator() {
        return coordinator;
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
        coordinator.assign(new FloorRequest(floor, RequestType.CAR_CALL, tick), elevator);
    }

    private Optional<Integer> dispatch(FloorRequest request) {
        validateFloor(request.floor());
        Optional<Integer> elevatorId = coordinator.dispatchHall(request, building.elevators(), tick);
        if (elevatorId.isEmpty()) {
            pendingHallRequests.add(request);
        }
        return elevatorId;
    }

    /** 推进系统一个时间步：重优化 → 分配积压 → 电梯运行 */
    public void step() {
        lastMigrationCount = coordinator.reoptimize(building.elevators(), tick);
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
            Optional<Integer> elevatorId = coordinator.dispatchHall(request, building.elevators(), tick);
            if (elevatorId.isEmpty()) {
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
        if (lastMigrationCount > 0) {
            lines.add("lastMigrations=" + lastMigrationCount);
        }
        return lines;
    }
}
