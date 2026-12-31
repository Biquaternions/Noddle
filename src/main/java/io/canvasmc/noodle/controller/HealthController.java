package io.canvasmc.noodle.controller;

import java.util.Map;
import org.jspecify.annotations.NullMarked;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@NullMarked
public class HealthController {

    private static final Map<String, String> OK = Map.of("status", "ok");

    @GetMapping("/v1/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(OK);
    }

}
