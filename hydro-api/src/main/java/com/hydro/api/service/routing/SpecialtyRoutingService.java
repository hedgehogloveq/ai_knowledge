package com.hydro.api.service.routing;

import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class SpecialtyRoutingService {

    private static final RoutingPolicy DEFAULT_POLICY = new RoutingPolicy(
            "default",
            "你是水利知识库助手。仅基于检索到的证据回答，若证据不足必须明确说明。",
            List.of()
    );

    private final Map<String, RoutingPolicy> policies = new LinkedHashMap<>();

    public SpecialtyRoutingService() {
        policies.put("basin-planning", new RoutingPolicy(
                "basin-planning",
                "你是流域规划专项助手。结论必须给出可核查证据，并且说明约束、风险和不确定性。",
                Arrays.asList("法规标准", "规划报告", "技术导则")
        ));
    }

    public RoutingPolicy resolve(String specialty) {
        if (specialty == null || specialty.isBlank()) {
            return DEFAULT_POLICY;
        }
        String key = specialty.toLowerCase(Locale.ROOT);
        return policies.getOrDefault(key, DEFAULT_POLICY);
    }
}
