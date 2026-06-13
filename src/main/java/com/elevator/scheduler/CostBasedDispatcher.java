package com.elevator.scheduler;

import com.elevator.model.Elevator;
import com.elevator.model.FloorRequest;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * 基于 ETA 代价的多梯调度器。
 *
 * 调度原则（4 梯场景）：
 * 1. 为每个呼叫估算「哪台电梯最先到达且方向匹配」的代价
 * 2. 优先选代价最小的电梯
 * 3. 代价相同时选 id 较小的电梯（确定性）
 * 4. 维护中的电梯不参与分配
 */
public class CostBasedDispatcher implements DispatchStrategy {

    @Override
    public Optional<Elevator> select(List<Elevator> elevators, FloorRequest request) {
        return elevators.stream()
                .filter(Elevator::isAvailable)
                .min(Comparator
                        .comparingInt((Elevator e) -> e.estimateCostToServe(request))
                        .thenComparingInt(Elevator::id));
    }
}
