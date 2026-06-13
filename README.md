# elevator-simulate

多电梯群控调度仿真器（Java）。模拟写字楼多台电梯如何接收厅外/轿内呼叫、分配任务并协同运行。

## 功能概览

- **4 梯群控**：20 层写字楼，离散 tick 仿真（移动、开门、关门）
- **SCAN 运行策略**：同向优先，端点折返清扫对向请求
- **多目标调度**：按加权代价选梯，支持运行模式切换
- **全局重优化**：每 tick 重新评估厅外呼叫，允许改派到更优电梯
- **承诺接客锁定**：电梯距目标 1 层内同向驶来时，不再迁移该呼叫

## 版本迭代

| 版本 | Commit | 说明 |
|------|--------|------|
| **v0.1** | `4e1a279` | 基础版：ETA 代价选梯，分配后不改派 |
| **v0.2** | `8840c76` | 优化版：多目标代价 + 全局重优化 + 呼叫迁移 |

查看两次迭代差异：[v0.1 → v0.2](https://github.com/austincao/elevator-simulate/compare/4e1a279...8840c76)

## 快速开始

**环境要求**：JDK 17+、Maven 3.6+

```bash
git clone https://github.com/austincao/elevator-simulate.git
cd elevator-simulate

# 运行测试
mvn test

# 运行演示（默认：乘客等待优先）
mvn -q exec:java -Dexec.mainClass=com.elevator.ElevatorApplication

# 或打包后运行
mvn -q package
java -jar target/elevator-1.0.0.jar
```

### 切换运行模式

启动参数可选 `PASSENGER_FIRST`（默认）、`ENERGY_SAVING`、`BALANCED`：

```bash
java -jar target/elevator-1.0.0.jar ENERGY_SAVING
```

| 模式 | 优化倾向 |
|------|----------|
| `PASSENGER_FIRST` | 尽快接到厅外乘客 |
| `ENERGY_SAVING` | 减少停靠与折返，偏省电 |
| `BALANCED` | 等待、能耗、负载折中 |

## 架构

```
ElevatorApplication          演示入口
    └── ElevatorController   群控：接收呼叫、驱动仿真
            ├── GlobalCoordinator   全局重优化 & 呼叫迁移
            ├── CostBasedDispatcher 多目标代价选梯
            └── Building / Elevator 楼宇与单梯 SCAN 运行
```

### 调度流程（v0.2）

```
厅外呼叫 → dispatchHall() 初次分配
    ↓
每 tick → reoptimize() 全局重评估（可迁移未接客呼叫）
    ↓
各电梯 tick() 按 SCAN 策略运行
```

### 多目标代价

每台电梯对每个呼叫估算 `ServiceCost`，加权求和选最小：

| 因素 | 含义 |
|------|------|
| `pickupTicks` | 接客 ETA（含中间停靠开门时间） |
| `alreadyWaitingTicks` | 乘客已等待时长（越久越优先） |
| `stopsUntilPickup` | 接客前停靠次数（能耗） |
| `directionReversals` | 折返次数（能耗） |
| `queueLoad` | 当前队列负载（均衡） |

## 项目结构

```
src/main/java/com/elevator/
├── ElevatorApplication.java       # 演示
├── model/
│   ├── Elevator.java              # 单梯状态机 + ETA 模拟
│   ├── FloorRequest.java          # 呼叫请求
│   └── ...
├── scheduler/
│   ├── CostBasedDispatcher.java   # 代价选梯
│   ├── GlobalCoordinator.java     # 全局协调 & 迁移
│   ├── DispatchObjective.java     # 运行模式枚举
│   ├── DispatchWeights.java       # 权重配置
│   └── ServiceCost.java           # 代价分解
└── system/
    ├── Building.java
    └── ElevatorController.java
```

## API 示例

```java
Building building = new Building("Tower-A", 1, 20, 4, 2);
ElevatorController controller = new ElevatorController(building, DispatchObjective.PASSENGER_FIRST);

controller.hallUp(5);          // 5 楼厅外上行 → 返回分配的电梯 id
controller.hallDown(12);       // 12 楼厅外下行
controller.carCall(1, 18);     // 1 号梯轿厢内去 18 楼

controller.step();             // 推进一个仿真 tick
controller.runUntilIdle(400);  // 运行至全部空闲
```

## 测试

```bash
mvn test
```

覆盖场景：最近空闲梯优先、顺路优先、节能模式惩罚、长等待加权、呼叫迁移、承诺接客锁定等（共 7 个测试）。

## License

MIT
