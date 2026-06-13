package com.elevator;

import com.elevator.system.Building;
import com.elevator.system.ElevatorController;

import java.util.Optional;

/**
 * 演示：20 层写字楼，4 台电梯，基于 ETA 代价的群控调度。
 */
public class ElevatorApplication {

    public static void main(String[] args) {
        Building building = new Building("Tower-A", 1, 20, 4, 2);
        ElevatorController controller = new ElevatorController(building);

        System.out.println("=== Elevator 群控系统 ===");
        System.out.println(building.name() + " | 楼层 " + building.minFloor() + "-" + building.maxFloor()
                + " | 电梯数 " + building.elevators().size());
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
        System.out.println("- CostBasedDispatcher：为每个呼叫估算各梯 ETA，选代价最小者");
        System.out.println("- 同向顺路优先：电梯继续当前方向，顺路停靠（SCAN）");
        System.out.println("- 4 梯初始分散在不同楼层，减少全部空驶到同一层");
        System.out.println("- 代价相同则按电梯编号确定性选择");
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
