package com.elevator.scheduler;

import com.elevator.model.Elevator;
import com.elevator.model.FloorRequest;
import com.elevator.model.RequestType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 全局群控协调器：维护厅外呼叫归属，并周期性重优化（含呼叫迁移）。
 *
 * 迁移约束（贴近真实系统）：
 * - 仅厅外呼叫可迁移，轿内按键不可改派
 * - 电梯已「承诺接客」（距目标 1 层且同向驶来）时锁定
 * - 新梯代价需明显更优才迁移，避免频繁抖动
 */
public class GlobalCoordinator {

    private final DispatchStrategy dispatcher;
    private final int reassignmentMargin;

    private final Map<Long, Integer> hallAssignmentByRequestId = new HashMap<>();

    public GlobalCoordinator(DispatchStrategy dispatcher) {
        this(dispatcher, 8);
    }

    public GlobalCoordinator(DispatchStrategy dispatcher, int reassignmentMargin) {
        this.dispatcher = dispatcher;
        this.reassignmentMargin = reassignmentMargin;
    }

    public Optional<Integer> dispatchHall(FloorRequest request, List<Elevator> elevators, long currentTick) {
        Optional<Elevator> selected = dispatcher.select(elevators, request, currentTick);
        if (selected.isEmpty()) {
            return Optional.empty();
        }
        assign(request, selected.get());
        return Optional.of(selected.get().id());
    }

    public void assign(FloorRequest request, Elevator elevator) {
        elevator.addStop(request);
        if (request.isHallCall()) {
            hallAssignmentByRequestId.put(request.id(), elevator.id());
        }
    }

    /**
     * 全局重优化：扫描所有未服务的厅外呼叫，在允许迁移时改派到更优电梯。
     */
    public int reoptimize(List<Elevator> elevators, long currentTick) {
        List<MigrationCandidate> candidates = collectReassignableHallCalls(elevators);
        int migrated = 0;

        for (MigrationCandidate candidate : candidates) {
            Elevator current = candidate.elevator();
            FloorRequest request = candidate.request();

            Optional<Elevator> best = dispatcher.select(elevators, request, currentTick);
            if (best.isEmpty() || best.get().id() == current.id()) {
                continue;
            }
            if (current.isCommittedToServe(request)) {
                continue;
            }

            int currentCost = dispatcherCost(current, request, currentTick);
            int bestCost = dispatcherCost(best.get(), request, currentTick);
            if (bestCost + reassignmentMargin >= currentCost) {
                continue;
            }

            if (current.removeStop(request)) {
                assign(request, best.get());
                migrated++;
            }
        }

        pruneServedAssignments(elevators);
        return migrated;
    }

    public Map<Long, Integer> hallAssignments() {
        return Map.copyOf(hallAssignmentByRequestId);
    }

    private int dispatcherCost(Elevator elevator, FloorRequest request, long currentTick) {
        if (dispatcher instanceof CostBasedDispatcher costBased) {
            return costBased.costOf(elevator, request, currentTick);
        }
        long waiting = Math.max(0, currentTick - request.createdAtTick());
        return elevator.estimateServiceCost(request).weightedTotal(DispatchWeights.passengerFirst(), waiting);
    }

    private List<MigrationCandidate> collectReassignableHallCalls(List<Elevator> elevators) {
        List<MigrationCandidate> candidates = new ArrayList<>();
        for (Elevator elevator : elevators) {
            for (FloorRequest request : elevator.assignedRequests()) {
                if (request.isHallCall() && elevator.hasStopFor(request)) {
                    candidates.add(new MigrationCandidate(elevator, request));
                }
            }
        }
        return candidates;
    }

    private void pruneServedAssignments(List<Elevator> elevators) {
        hallAssignmentByRequestId.entrySet().removeIf(entry -> {
            int elevatorId = entry.getValue();
            return elevators.stream()
                    .filter(e -> e.id() == elevatorId)
                    .noneMatch(e -> e.assignedRequests().stream().anyMatch(r -> r.id() == entry.getKey()));
        });
    }

    private record MigrationCandidate(Elevator elevator, FloorRequest request) {}
}
