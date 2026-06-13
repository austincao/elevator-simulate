package com.elevator.system;

import com.elevator.model.Elevator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Building {
    private final String name;
    private final int minFloor;
    private final int maxFloor;
    private final List<Elevator> elevators;

    public Building(String name, int minFloor, int maxFloor, int elevatorCount, int doorOpenTicks) {
        if (elevatorCount < 1) {
            throw new IllegalArgumentException("elevatorCount must be >= 1");
        }
        this.name = name;
        this.minFloor = minFloor;
        this.maxFloor = maxFloor;
        List<Elevator> list = new ArrayList<>();
        for (int i = 1; i <= elevatorCount; i++) {
            // 初始分散在不同楼层，避免 4 梯全挤在 1 层
            int initialFloor = minFloor + ((i - 1) * (maxFloor - minFloor) / elevatorCount);
            list.add(new Elevator(i, minFloor, maxFloor, initialFloor, doorOpenTicks));
        }
        this.elevators = Collections.unmodifiableList(list);
    }

    public String name() {
        return name;
    }

    public int minFloor() {
        return minFloor;
    }

    public int maxFloor() {
        return maxFloor;
    }

    public List<Elevator> elevators() {
        return elevators;
    }
}
