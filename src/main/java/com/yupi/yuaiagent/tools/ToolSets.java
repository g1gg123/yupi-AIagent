package com.yupi.yuaiagent.tools;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

import org.springframework.ai.tool.ToolCallback;

/**
 * 合并本地工具和mcp工具
 */
public final class ToolSets {
    private ToolSets() {}

    public static ToolCallback[] merge(ToolCallback[] localTools, ToolCallback[] mcpTools) {
        Map<String, ToolCallback> toolsByName = new LinkedHashMap<>();
        addAll(toolsByName, localTools, "local");
        addAll(toolsByName, mcpTools, "mcp");
        return toolsByName.values().toArray(ToolCallback[]::new);
    }

    private static void addAll(Map<String, ToolCallback> toolsByName, ToolCallback[] tools,String source) {
        if(tools==null || tools.length==0){
            return;
        }

        Arrays.stream(tools).forEach(tool -> {
            String name=tool.getToolDefinition().name();
            ToolCallback previous=toolsByName.putIfAbsent(name, tool);
            if(previous!=null){
                throw new IllegalArgumentException("Duplicate tool name: "+name+" from "+source);
            }

        });
    }


    /**
     * 为工具集合增加白名单选择,同时检测白名单中是否有没有注册成功的工具
     * @param candidates
     * @param allowedNames
     * @return
     */
    public static ToolCallback[] select(ToolCallback[] candidates, Set<String> allowedNames) {
        ToolCallback[] selected = Arrays.stream(candidates)
                .filter(tool -> allowedNames.contains(tool.getToolDefinition().name()))
                .toArray(ToolCallback[]::new);
        Set<String> actualNames=Arrays.stream(selected).map(tool -> tool.getToolDefinition().name()).collect(java.util.stream.Collectors.toSet());
        
        Set<String> missing = new java.util.HashSet<>(allowedNames);
        missing.removeAll(actualNames);
        if (!missing.isEmpty()) {
            throw new IllegalStateException(
                    "Required tools were not found: " + missing);
        }

        return selected;
    }   

}  