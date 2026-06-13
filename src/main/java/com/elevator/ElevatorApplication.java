package com.elevator;

import com.elevator.scheduler.DispatchObjective;
import com.elevator.system.Building;
import com.elevator.system.ElevatorController;

import java.util.Optional;

/**
 * 演示：20 层写字楼，4 台电梯，多目标群控 + 全局重优化。
 */
public class ElevatorApplication {

    public static void main(String[] args) {
        DispatchObjective objective = parseObjective(args);
        Building building = new Building("Tower-A", 1, 20, 4, 2);
        ElevatorController controller = new ElevatorController(building, objective);

        System.out.println("=== Elevator 群控系统 ===");
        System.out.println(building.name() + " | 楼层 " + building.minFloor() + "-" + building.maxFloor()
                + " | 电梯数 " + building.elevators().size()
                + " | 优化目标 " + objective);
        printState(controller, "初始");

        assign(controller, "3F 上行", controller.hallUp(3));
        assign(controller, "5F 上行", controller.hallUp(5));
        assign(controller, "8F 上行", controller.hallUp(8));
        assign(controller, "12F 下行", controller.hallDown(12));
        assign(controller, "15F 下行", controller.hallDown(15));
        assign(controller, "1F 上行", controller.hallUp(1));

        runAndPrint(controller, 40, "高峰调度");

        controller.carCall(1, 18);
        controller.carCall(2, 2);
        runAndPrint(controller, 50, "轿厢内追加");

        System.out.println("\n调度策略说明：");
        System.out.println("- 多目标代价：接客 ETA / 已等待 / 停靠能耗 / 折返 / 负载均衡");
        System.out.println("- 运行模式：PASSENGER_FIRST | ENERGY_SAVING | BALANCED（可通过启动参数切换）");
        System.out.println("- 每 tick 全局重优化：厅外未接客呼叫可在代价明显更优时迁移");
        System.out.println("- 承诺接客锁定：距目标 1 层内同向驶来时不再改派");
    }

    private static DispatchObjective parseObjective(String[] args) {
        if (args.length == 0) {
            return DispatchObjective.PASSENGER_FIRST;
        }
        try {
            return DispatchObjective.valueOf(args[0].toUpperCase());
        } catch (IllegalArgumentException e) {
            return DispatchObjective.PASSENGER_FIRST;
        }
    }

    private static void assign(ElevatorController controller, String label, Optional<Integer> elevatorId) {
        if (elevatorId.isPresent()) {
            System.out.printf("  [%s] → 分配给 Elevator#%d%n", label, elevatorId.get());
        } else {
            System.out.printf("  [%s] → 暂无可用电梯，进入等待队列%n", label);
        }
    }

    private static void runAndPrint(ElevatorController controller, int ticks, String phase) {
        System.out.println("\n--- " + phase + " (仿真 " + ticks + " tick) ---");
        for (int i = 0; i < ticks; i++) {
            controller.step();
        }
        printState(controller, phase + " 结束");
    }

    private static void printState(ElevatorController controller, String label) {
        System.out.println("\n[" + label + "]");
        controller.snapshot().forEach(System.out::println);
    }
}
