package com.nexusflow.agent.domain.enums;

/**
 * Agent 状态机生命周期状态
 */
public enum AgentState {
    IDLE,
    PLANNING,
    EXECUTING,
    OBSERVING,
    SYNTHESIZING,
    COMPLETED,
    FAILED
}
