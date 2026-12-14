package com.nexusflow.agent.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ToolDescriptor {
    private String name;
    private String displayName;
    private String description;
    private String category;
    private Map<String, Object> parametersSchema;
    private String exampleInput;
}
