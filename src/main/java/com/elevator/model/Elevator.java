package com.elevator.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

/**
 * 单台电梯：维护当前楼层、运行方向、待停靠楼层队列。
 * 采用 SCAN 策略：同向优先，到达端点后反向清扫对向请求。
 */
public class Elevator {
    private final int id;
    private final int minFloor;
    private final int maxFloor;
    private final int doorOpenTicks;

    private int currentFloor;
    private Direction direction = Direction.IDLE;
    private ElevatorState state = ElevatorState.IDLE;
    private int doorRemainingTicks;

    private final TreeSet<Integer> upStops = new TreeSet<>();
    private final TreeSet<Integer> downStops = new TreeSet<>(Comparator.reverseOrder());
    private final List<FloorRequest> assignedRequests = new ArrayList<>();

    public Elevator(int id, int minFloor, int maxFloor, int initialFloor, int doorOpenTicks) {
        if (minFloor > maxFloor) {
            throw new IllegalArgumentException("minFloor must be <= maxFloor");
        }
        this.id = id;
        this.minFloor = minFloor;
        this.maxFloor = maxFloor;
        this.currentFloor = clamp(initialFloor);
        this.doorOpenTicks = doorOpenTicks;
    }

    public int id() {
        return id;
    }

    public int currentFloor() {
        return currentFloor;
    }

    public Direction direction() {
        return direction;
    }

    public ElevatorState state() {
        return state;
    }

    public boolean isAvailable() {
        return state != ElevatorState.MAINTENANCE;
    }

    public List<FloorRequest> assignedRequests() {
        return List.copyOf(assignedRequests);
    }

    public boolean hasPendingStops() {
        return !upStops.isEmpty() || !downStops.isEmpty();
    }

    public void addStop(FloorRequest request) {
        int floor = clamp(request.floor());
        assignedRequests.add(request);
        switch (request.type()) {
            case HALL_UP, CAR_CALL -> upStops.add(floor);
            case HALL_DOWN -> downStops.add(floor);
        }
        refreshDirection();
    }

    /** 推进一个仿真 tick：移动或开关门 */
    public void tick() {
        if (state == ElevatorState.MAINTENANCE) {
            return;
        }
        if (state == ElevatorState.DOOR_OPEN) {
            doorRemainingTicks--;
            if (doorRemainingTicks <= 0) {
                state = hasPendingStops() ? ElevatorState.MOVING : ElevatorState.IDLE;
                if (state == ElevatorState.IDLE) {
                    direction = Direction.IDLE;
                }
            }
            return;
        }

        if (!hasPendingStops()) {
            state = ElevatorState.IDLE;
            direction = Direction.IDLE;
            return;
        }

        refreshDirection();
        if (direction == Direction.IDLE) {
            return;
        }

        if (shouldStopHere()) {
            openDoor();
            return;
        }

        state = ElevatorState.MOVING;
        if (direction == Direction.UP) {
            if (currentFloor >= maxFloor) {
                direction = Direction.IDLE;
                state = ElevatorState.IDLE;
                return;
            }
            currentFloor++;
        } else {
            if (currentFloor <= minFloor) {
                direction = Direction.IDLE;
                state = ElevatorState.IDLE;
                return;
            }
            currentFloor--;
        }

        if (shouldStopHere()) {
            openDoor();
        }
    }

    private void openDoor() {
        upStops.remove(currentFloor);
        downStops.remove(currentFloor);
        assignedRequests.removeIf(r -> r.floor() == currentFloor);
        state = ElevatorState.DOOR_OPEN;
        doorRemainingTicks = doorOpenTicks;
        refreshDirection();
    }

    private boolean shouldStopHere() {
        return upStops.contains(currentFloor) || downStops.contains(currentFloor);
    }

    private void refreshDirection() {
        if (direction == Direction.UP) {
            if (upStops.contains(currentFloor) || upStops.ceiling(currentFloor + 1) != null) {
                return;
            }
            if (downStops.stream().anyMatch(f -> f > currentFloor)) {
                return;
            }
            if (!downStops.isEmpty()) {
                direction = Direction.DOWN;
                return;
            }
            direction = Direction.IDLE;
            return;
        }

        if (direction == Direction.DOWN) {
            if (downStops.contains(currentFloor) || downStops.floor(currentFloor - 1) != null) {
                return;
            }
            if (upStops.stream().anyMatch(f -> f < currentFloor)) {
                return;
            }
            if (!upStops.isEmpty()) {
                direction = Direction.UP;
                return;
            }
            direction = Direction.IDLE;
            return;
        }

        Integer nextUp = resolveNextUpStop(currentFloor);
        Integer nextDown = resolveNextDownStop(currentFloor);
        direction = chooseCloserDirection(currentFloor, nextUp, nextDown);
    }

    private Integer resolveNextUpStop(int floor) {
        Integer next = upStops.ceiling(floor);
        if (next == null && !upStops.isEmpty()) {
            next = upStops.first();
        }
        return next;
    }

    private Integer resolveNextDownStop(int floor) {
        Integer next = downStops.floor(floor);
        if (next == null && !downStops.isEmpty()) {
            next = downStops.first();
        }
        return next;
    }

    private Direction chooseCloserDirection(int floor, Integer nextUp, Integer nextDown) {
        if (nextUp == null && nextDown == null) {
            return Direction.IDLE;
        }
        if (nextUp == null) {
            return nextDown >= floor ? Direction.UP : Direction.DOWN;
        }
        if (nextDown == null) {
            return nextUp >= floor ? Direction.UP : Direction.DOWN;
        }
        int upDist = Math.abs(nextUp - floor);
        int downDist = Math.abs(floor - nextDown);
        if (upDist <= downDist) {
            return nextUp >= floor ? Direction.UP : Direction.DOWN;
        }
        return nextDown >= floor ? Direction.UP : Direction.DOWN;
    }

    /**
     * 估算到达目标楼层并完成停靠的代价（tick 数），供调度器选梯。
     */
    public int estimateCostToServe(FloorRequest request) {
        int target = clamp(request.floor());
        SimulationSnapshot snap = simulateToInclude(target, request.hallDirection());
        return snap.ticks + snap.pendingStops * 2;
    }

    private SimulationSnapshot simulateToInclude(int target, Direction hallDirection) {
        int floor = currentFloor;
        Direction dir = direction;
        TreeSet<Integer> simUp = new TreeSet<>(upStops);
        TreeSet<Integer> simDown = new TreeSet<>(Comparator.reverseOrder());
        simDown.addAll(downStops);

        switch (requestTypeForSimulation(hallDirection)) {
            case HALL_UP, CAR_CALL -> simUp.add(target);
            case HALL_DOWN -> simDown.add(target);
        }

        int ticks = 0;
        int safety = (maxFloor - minFloor + 1) * 8;
        while (ticks < safety) {
            if (atStop(floor, dir, simUp, simDown, target, hallDirection)) {
                return new SimulationSnapshot(ticks, simUp.size() + simDown.size());
            }
            dir = pickDirection(floor, dir, simUp, simDown);
            if (dir == Direction.IDLE) {
                return new SimulationSnapshot(ticks + 999, simUp.size() + simDown.size());
            }
            if (dir == Direction.UP) {
                floor++;
            } else {
                floor--;
            }
            ticks++;
        }
        return new SimulationSnapshot(ticks + 999, simUp.size() + simDown.size());
    }

    private static RequestType requestTypeForSimulation(Direction hallDirection) {
        return hallDirection == Direction.DOWN ? RequestType.HALL_DOWN : RequestType.CAR_CALL;
    }

    private static boolean atStop(int floor, Direction dir, TreeSet<Integer> simUp, TreeSet<Integer> simDown,
                                int target, Direction hallDirection) {
        if (floor != target) {
            return false;
        }
        if (hallDirection == Direction.UP) {
            return dir == Direction.UP || dir == Direction.IDLE;
        }
        if (hallDirection == Direction.DOWN) {
            return dir == Direction.DOWN || dir == Direction.IDLE;
        }
        return simUp.contains(floor) || simDown.contains(floor);
    }

    private static Direction pickDirection(int floor, Direction dir, TreeSet<Integer> simUp, TreeSet<Integer> simDown) {
        if (dir == Direction.UP) {
            if (!simUp.isEmpty() && simUp.last() >= floor) {
                return Direction.UP;
            }
            if (!simDown.isEmpty()) {
                return Direction.DOWN;
            }
            return Direction.IDLE;
        }
        if (dir == Direction.DOWN) {
            if (!simDown.isEmpty() && simDown.last() <= floor) {
                return Direction.DOWN;
            }
            if (!simUp.isEmpty()) {
                return Direction.UP;
            }
            return Direction.IDLE;
        }
        Integer nextUp = simUp.ceiling(floor);
        if (nextUp == null && !simUp.isEmpty()) {
            nextUp = simUp.first();
        }
        Integer nextDown = simDown.floor(floor);
        if (nextDown == null && !simDown.isEmpty()) {
            nextDown = simDown.first();
        }
        if (nextUp == null && nextDown == null) {
            return Direction.IDLE;
        }
        if (nextUp == null) {
            return nextDown >= floor ? Direction.UP : Direction.DOWN;
        }
        if (nextDown == null) {
            return nextUp >= floor ? Direction.UP : Direction.DOWN;
        }
        int upDist = Math.abs(nextUp - floor);
        int downDist = Math.abs(floor - nextDown);
        if (upDist <= downDist) {
            return nextUp >= floor ? Direction.UP : Direction.DOWN;
        }
        return nextDown >= floor ? Direction.UP : Direction.DOWN;
    }

    private int clamp(int floor) {
        return Math.max(minFloor, Math.min(maxFloor, floor));
    }

    @Override
    public String toString() {
        return "Elevator#" + id + "{floor=" + currentFloor + ", dir=" + direction + ", state=" + state
                + ", up=" + upStops + ", down=" + downStops + "}";
    }

    private record SimulationSnapshot(int ticks, int pendingStops) {}
}
