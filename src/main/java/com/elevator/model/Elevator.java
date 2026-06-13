package com.elevator.model;

import com.elevator.scheduler.ServiceCost;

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
        if (assignedRequests.stream().anyMatch(r -> r.id() == request.id())) {
            return;
        }
        assignedRequests.add(request);
        switch (request.type()) {
            case HALL_UP, CAR_CALL -> upStops.add(floor);
            case HALL_DOWN -> downStops.add(floor);
        }
        refreshDirection();
    }

    public boolean hasStopFor(FloorRequest request) {
        int floor = clamp(request.floor());
        boolean inQueue = switch (request.type()) {
            case HALL_UP, CAR_CALL -> upStops.contains(floor);
            case HALL_DOWN -> downStops.contains(floor);
        };
        return inQueue && assignedRequests.stream().anyMatch(r -> r.id() == request.id());
    }

    public boolean removeStop(FloorRequest request) {
        boolean removed = assignedRequests.removeIf(r -> r.id() == request.id());
        if (!removed) {
            return false;
        }
        int floor = clamp(request.floor());
        switch (request.type()) {
            case HALL_UP, CAR_CALL -> {
                boolean stillNeeded = assignedRequests.stream()
                        .anyMatch(r -> r.floor() == floor
                                && (r.type() == RequestType.HALL_UP || r.type() == RequestType.CAR_CALL));
                if (!stillNeeded) {
                    upStops.remove(floor);
                }
            }
            case HALL_DOWN -> {
                boolean stillNeeded = assignedRequests.stream()
                        .anyMatch(r -> r.floor() == floor && r.type() == RequestType.HALL_DOWN);
                if (!stillNeeded) {
                    downStops.remove(floor);
                }
            }
        }
        refreshDirection();
        return true;
    }

    /**
     * 电梯是否已「承诺接客」：距目标 1 层内同向驶来，或正在/即将在该层开门。
     * 处于此状态的厅外呼叫不允许迁移。
     */
    public boolean isCommittedToServe(FloorRequest request) {
        if (!hasStopFor(request)) {
            return false;
        }
        int target = clamp(request.floor());
        if (currentFloor == target) {
            return state == ElevatorState.DOOR_OPEN || shouldStopHere();
        }
        if (state != ElevatorState.MOVING || Math.abs(currentFloor - target) > 1) {
            return false;
        }
        return switch (request.type()) {
            case HALL_UP -> direction == Direction.UP;
            case HALL_DOWN -> direction == Direction.DOWN;
            case CAR_CALL -> (currentFloor < target && direction == Direction.UP)
                    || (currentFloor > target && direction == Direction.DOWN);
        };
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

        // IDLE：选择最近方向的队列（含目标在反方向的情况）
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
     * 多目标代价估算：模拟 SCAN 运行至接客，计入移动、开门、折返与队列负载。
     */
    public ServiceCost estimateServiceCost(FloorRequest request) {
        SimulationSnapshot snap = simulateToServe(request);
        return new ServiceCost(
                snap.pickupTicks,
                snap.stopsUntilPickup,
                snap.directionReversals,
                snap.queueLoad
        );
    }

    /**
     * @deprecated 使用 {@link #estimateServiceCost(FloorRequest)}；保留供旧测试兼容。
     */
    @Deprecated
    public int estimateCostToServe(FloorRequest request) {
        ServiceCost cost = estimateServiceCost(request);
        return cost.pickupTicks() + cost.queueLoad() * 2;
    }

    private SimulationSnapshot simulateToServe(FloorRequest request) {
        int target = clamp(request.floor());
        Direction hallDirection = request.hallDirection();

        int floor = currentFloor;
        Direction dir = direction;
        TreeSet<Integer> simUp = new TreeSet<>(upStops);
        TreeSet<Integer> simDown = new TreeSet<>(Comparator.reverseOrder());
        simDown.addAll(downStops);

        switch (requestTypeForSimulation(hallDirection)) {
            case HALL_UP, CAR_CALL -> simUp.add(target);
            case HALL_DOWN -> simDown.add(target);
        }

        int queueLoad = simUp.size() + simDown.size();
        int pickupTicks = 0;
        int stopsUntilPickup = 0;
        int reversals = 0;
        int safety = (maxFloor - minFloor + 1) * 12;

        for (int step = 0; step < safety; step++) {
            if (atStop(floor, dir, simUp, simDown, target, hallDirection)) {
                stopsUntilPickup++;
                pickupTicks += doorOpenTicks;
                return new SimulationSnapshot(pickupTicks, stopsUntilPickup, reversals, queueLoad);
            }

            if (shouldSimStopHere(floor, simUp, simDown, target, hallDirection)) {
                stopsUntilPickup++;
                pickupTicks += doorOpenTicks;
                simUp.remove(floor);
                simDown.remove(floor);
                dir = pickDirection(floor, dir, simUp, simDown);
                continue;
            }

            Direction prevDir = dir;
            dir = pickDirection(floor, dir, simUp, simDown);
            if (prevDir != Direction.IDLE && dir != Direction.IDLE && prevDir != dir) {
                reversals++;
            }
            if (dir == Direction.IDLE) {
                return new SimulationSnapshot(pickupTicks + 999, stopsUntilPickup, reversals, queueLoad);
            }
            if (dir == Direction.UP) {
                floor++;
            } else {
                floor--;
            }
            pickupTicks++;
        }
        return new SimulationSnapshot(pickupTicks + 999, stopsUntilPickup, reversals, queueLoad);
    }

    private static boolean shouldSimStopHere(int floor, TreeSet<Integer> simUp, TreeSet<Integer> simDown,
                                             int target, Direction hallDirection) {
        if (floor == target) {
            return false;
        }
        return simUp.contains(floor) || simDown.contains(floor);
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
            return simUp.contains(target);
        }
        if (hallDirection == Direction.DOWN) {
            return simDown.contains(target);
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

    private record SimulationSnapshot(
            int pickupTicks,
            int stopsUntilPickup,
            int directionReversals,
            int queueLoad
    ) {}
}
