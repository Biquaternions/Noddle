package io.canvasmc.noodle.controller.admin;

import io.canvasmc.noodle.database.entity.IpBlockEntity;
import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.model.request.CreateIpBlockRequest;
import io.canvasmc.noodle.model.response.IpBlockResponse;
import io.canvasmc.noodle.security.authentication.AccountPrincipal;
import io.canvasmc.noodle.service.IpBlockService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/admin/ip-blocks")
@NullMarked
@RequiredArgsConstructor
public class AdminIpBlockController {

    private final IpBlockService blocks;

    @GetMapping
    public ResponseEntity<List<IpBlockResponse>> list() {
        return ResponseEntity.ok(this.blocks.list().stream().map(AdminIpBlockController::toResponse).toList());
    }

    @PostMapping
    public ResponseEntity<IpBlockResponse> create(
            final @AuthenticationPrincipal AccountPrincipal principal,
            final @Valid @RequestBody CreateIpBlockRequest request
    ) throws ApiException {
        final long id = this.blocks.add(request.network(), request.reason(), request.expiresAt(), principal.id());
        final IpBlockEntity created = this.blocks.list().stream()
                .filter((block) -> Objects.equals(block.getId(), id))
                .findFirst()
                .orElseThrow();
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(created));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(final @PathVariable long id) throws ApiException {
        this.blocks.remove(id);
        return ResponseEntity.noContent().build();
    }

    private static IpBlockResponse toResponse(final IpBlockEntity block) {
        return new IpBlockResponse(
                Objects.requireNonNull(block.getId()),
                block.getNetwork(),
                block.getReason(),
                block.getCreatedAt(),
                block.getExpiresAt()
        );
    }

}
