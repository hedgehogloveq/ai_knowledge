package com.hydro.api.service.routing;

import java.util.List;

public record RoutingPolicy(
        String specialty,
        String systemPrompt,
        List<String> preferredSources
) {
}
