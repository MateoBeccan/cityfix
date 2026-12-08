package com.backend.cityfix.demo;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class DemoDiscoveryController {
    private final ObjectProvider<DemoSettings> settings;

    DemoDiscoveryController(ObjectProvider<DemoSettings> settings) {
        this.settings = settings;
    }

    @GetMapping("/api/demo/config")
    ConfigurationView config() {
        var demo = settings.getIfAvailable();
        return new ConfigurationView(demo != null, demo != null && demo.creationEnabled());
    }

    record ConfigurationView(boolean enabled, boolean creationEnabled) {}
}
