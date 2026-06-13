package com.elevator.scheduler;

/**
 * 群控优化目标预设，对应真实电梯系统的运行模式切换。
 */
public enum DispatchObjective {
    /** 乘客等待优先：尽快接到厅外呼叫 */
    PASSENGER_FIRST,
    /** 节能优先：减少停靠与折返 */
    ENERGY_SAVING,
    /** 均衡：等待、能耗、负载折中 */
    BALANCED
}
