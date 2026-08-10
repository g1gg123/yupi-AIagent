package com.yupi.yuaiagent.flow.model;

import java.util.ArrayList;
import java.util.List;

import lombok.Data;
import lombok.NoArgsConstructor;


/**
 * 完整的计划
 * ExecutionPlan
 */
@Data
@NoArgsConstructor
public class ExecutionPlan {

    private String goal;
    private List<PlanStep> steps = new ArrayList<>();
    private int version = 1;
    private int replanCount;
}