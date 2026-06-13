package com.elevator.scheduler;

/**
 * 单次派梯代价分解，供多目标加权比较。
 */
public record ServiceCost(
        int pickupTicks,
        int stopsUntilPickup,
        int directionReversals,
        int queueLoad
) {
    public int weightedTotal(DispatchWeights weights, long alreadyWaitingTicks) {
        return weights.waitWeight() * pickupTicks
                + weights.waitingPenaltyWeight() * (int) alreadyWaitingTicks
                + weights.stopWeight() * stopsUntilPickup
                + weights.reversalWeight() * directionReversals
                + weights.loadWeight() * queueLoad;
    }
}
