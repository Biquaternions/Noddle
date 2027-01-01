package io.canvasmc.noodle.controller.admin;

import io.canvasmc.noodle.database.entity.AdminEntity;
import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.model.request.CreateAdminRequest;
import io.canvasmc.noodle.model.request.SetPasswordRequest;
import io.canvasmc.noodle.model.request.UpdateAdminRequest;
import io.canvasmc.noodle.model.response.AdminResponse;
import io.canvasmc.noodle.security.authentication.AccountPrincipal;
import io.canvasmc.noodle.service.AdminService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/admin/admins")
@NullMarked
@RequiredArgsConstructor
public class AdminAccountController {

    private final AdminService admins;

    @GetMapping
    public ResponseEntity<List<AdminResponse>> list() {
        return ResponseEntity.ok(this.admins.list().stream().map(this::toResponse).toList());
    }

    @PostMapping
    public ResponseEntity<AdminResponse> create(
            final @AuthenticationPrincipal AccountPrincipal principal,
            final @Valid @RequestBody CreateAdminRequest request
    ) throws ApiException {
        final AdminEntity created = this.admins.create(request.username(), request.password(),
                request.permissions(), principal.id());
        return ResponseEntity.status(HttpStatus.CREATED).body(this.toResponse(created));
    }

    @PutMapping("/{id}")
    public ResponseEntity<AdminResponse> update(
            final @PathVariable long id,
            final @Valid @RequestBody UpdateAdminRequest request
    ) throws ApiException {
        return ResponseEntity.ok(this.toResponse(this.admins.update(id, request.permissions(), request.enabled())));
    }

    @PutMapping("/{id}/password")
    public ResponseEntity<Void> setPassword(
            final @PathVariable long id,
            final @Valid @RequestBody SetPasswordRequest request
    ) throws ApiException {
        this.admins.setPassword(id, request.password());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(final @AuthenticationPrincipal AccountPrincipal principal,
            final @PathVariable long id) throws ApiException {
        this.admins.delete(id, principal.id());
        return ResponseEntity.noContent().build();
    }

    private AdminResponse toResponse(final AdminEntity admin) {
        return new AdminResponse(
                Objects.requireNonNull(admin.getId()),
                admin.getUsername(),
                admin.isRoot(),
                admin.isEnabled(),
                this.admins.permissionsOf(admin),
                admin.getCreatedAt(),
                admin.getLastLoginAt()
        );
    }

}
