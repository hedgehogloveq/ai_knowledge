package com.hydro.core.plugin;

import com.hydro.spi.SpecialtyPlugin;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Component
public class PluginRegistry {

    private final Map<String, SpecialtyPlugin> plugins = new ConcurrentHashMap<>();

    public PluginRegistry() {
        ServiceLoader.load(SpecialtyPlugin.class).forEach(plugin -> plugins.put(plugin.name(), plugin));
    }

    public Optional<SpecialtyPlugin> findByName(String name) {
        return Optional.ofNullable(plugins.get(name));
    }

    public List<String> listNames() {
        return plugins.keySet().stream().sorted().collect(Collectors.toList());
    }
}
