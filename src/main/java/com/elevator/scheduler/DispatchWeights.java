package com.elevator.scheduler;

/**
 * 多目标代价权重。真实群控中可通过 BMS/运维面板切换运行模式。
 */
public record DispatchWeights(
        int waitWeight,
        int waitingPenaltyWeight,
        int stopWeight,
        int reversalWeight,
        int loadWeight
) {
    public static DispatchWeights forObjective(DispatchObjective objective) {
        return switch (objective) {
            case PASSENGER_FIRST -> passengerFirst();
            case ENERGY_SAVING -> energySaving();
            case BALANCED -> balanced();
        };
    }

    public static DispatchWeights passengerFirst() {
        return new DispatchWeights(10, 6, 2, 5, 3);
    }

    public static DispatchWeights energySaving() {
        return new DispatchWeights(4, 2, 12, 18, 4);
    }

    public static DispatchWeights balanced() {
        return new DispatchWeights(8, 4, 6, 10, 7);
    }
}
