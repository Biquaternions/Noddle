package io.canvasmc.noodle.controller.admin;

import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.model.response.SettingResponse;
import io.canvasmc.noodle.security.authentication.AccountPrincipal;
import io.canvasmc.noodle.settings.NoodleSettings;
import io.canvasmc.noodle.settings.Setting;
import io.canvasmc.noodle.settings.SettingsService;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/admin/settings")
@NullMarked
@RequiredArgsConstructor
public class AdminSettingsController {

    private final SettingsService settings;

    @GetMapping
    public ResponseEntity<List<SettingResponse>> list() {
        return ResponseEntity.ok(this.responses());
    }

    @PutMapping
    public ResponseEntity<List<SettingResponse>> update(
            final @AuthenticationPrincipal AccountPrincipal principal,
            final @RequestBody Map<String, String> changes
    ) throws ApiException {
        this.settings.update(changes, principal.id());
        return ResponseEntity.ok(this.responses());
    }

    private List<SettingResponse> responses() {
        final Map<String, String> values = this.settings.values();
        return NoodleSettings.ALL.stream()
                .map((setting) -> toResponse(setting, Objects.requireNonNull(values.get(setting.key()))))
                .toList();
    }

    private static <T> SettingResponse toResponse(final Setting<T> setting, final String value) {
        return new SettingResponse(
                setting.key(),
                setting.type().name(),
                value,
                setting.type().format(setting.defaultValue()),
                setting.description()
        );
    }

}
