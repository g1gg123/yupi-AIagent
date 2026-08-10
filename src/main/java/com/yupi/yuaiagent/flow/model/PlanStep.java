package com.yupi.yuaiagent.flow.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;


/**
 * 计划步骤
 * PlanStep
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PlanStep {

    private String id;
    private String description;
    private String agentName;
    private PlanStepStatus status = PlanStepStatus.NOT_STARTED;
    private String result;
    private String lastError;
    private int retryCount;
}