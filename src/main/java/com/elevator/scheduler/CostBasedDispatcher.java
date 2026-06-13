package com.elevator.scheduler;

import com.elevator.model.Elevator;
import com.elevator.model.FloorRequest;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * 基于多目标加权代价的群控调度器。
 *
 * 代价 = 接客 ETA + 已等待时间 + 停靠能耗 + 折返能耗 + 负载均衡。
 */
public class CostBasedDispatcher implements DispatchStrategy {

    private final DispatchWeights weights;

    public CostBasedDispatcher() {
        this(DispatchWeights.passengerFirst());
    }

    public CostBasedDispatcher(DispatchObjective objective) {
        this(DispatchWeights.forObjective(objective));
    }

    public CostBasedDispatcher(DispatchWeights weights) {
        this.weights = weights;
    }

    public DispatchWeights weights() {
        return weights;
    }

    @Override
    public Optional<Elevator> select(List<Elevator> elevators, FloorRequest request, long currentTick) {
        return elevators.stream()
                .filter(Elevator::isAvailable)
                .min(Comparator
                        .comparingInt((Elevator e) -> costOf(e, request, currentTick))
                        .thenComparingInt(Elevator::id));
    }

    public int costOf(Elevator elevator, FloorRequest request, long currentTick) {
        long waiting = Math.max(0, currentTick - request.createdAtTick());
        return elevator.estimateServiceCost(request).weightedTotal(weights, waiting);
    }
}
