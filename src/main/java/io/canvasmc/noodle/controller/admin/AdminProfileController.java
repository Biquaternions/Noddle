package io.canvasmc.noodle.controller.admin;

import io.canvasmc.noodle.database.entity.ProfileEntity;
import io.canvasmc.noodle.database.entity.UserEntity;
import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.exception.ErrorCode;
import io.canvasmc.noodle.model.response.AdminProfilePageResponse;
import io.canvasmc.noodle.model.response.AdminProfileResponse;
import io.canvasmc.noodle.model.response.ProfileResponse;
import io.canvasmc.noodle.service.ProfileService;
import io.canvasmc.noodle.types.ProfilePage;
import io.canvasmc.noodle.util.AddressUtil;
import io.canvasmc.noodle.util.KeyCodec;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.InetAddress;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/admin/profiles")
@NullMarked
@RequiredArgsConstructor
public class AdminProfileController {

    private final ProfileService profiles;
    private final KeyCodec keys;

    @GetMapping
    public ResponseEntity<AdminProfilePageResponse> list(
            final @RequestParam(required = false) @Nullable Long user,
            final @RequestParam(required = false) @Nullable String address,
            final @RequestParam(required = false) @Nullable String cursor,
            final @RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit
    ) throws ApiException {
        final InetAddress uploader = address == null ? null : parseAddress(address);
        final ProfilePage page = this.profiles.listAll(user, uploader, cursor, limit);
        final List<AdminProfileResponse> profiles = page.profiles().stream().map(this::toAdminResponse).toList();
        return ResponseEntity.ok(new AdminProfilePageResponse(profiles, page.nextCursor()));
    }

    @DeleteMapping("/{key}")
    public ResponseEntity<Void> delete(final @PathVariable String key) throws ApiException {
        this.profiles.deleteAny(key);
        return ResponseEntity.noContent().build();
    }

    private static InetAddress parseAddress(final String address) throws ApiException {
        final InetAddress parsed = AddressUtil.canonical(address);
        if (parsed == null) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "Not an address");
        }
        return parsed;
    }

    private AdminProfileResponse toAdminResponse(final ProfileEntity profile) {
        final UserEntity owner = profile.getUser();
        final InetAddress uploaderIp = profile.getUploaderIp();
        return new AdminProfileResponse(
                this.toResponse(profile),
                owner == null ? null : owner.getId(),
                uploaderIp == null ? null : uploaderIp.getHostAddress()
        );
    }

    private ProfileResponse toResponse(final ProfileEntity profile) {
        return new ProfileResponse(
                this.keys.encode(Objects.requireNonNull(profile.getId())),
                profile.getPlatformName(),
                profile.getPlatformVersion(),
                profile.getMinecraftVersion(),
                profile.getProfilerVersion(),
                profile.getStartedAt(),
                profile.getDurationMicros(),
                profile.getMode(),
                profile.getSizeBytes(),
                profile.getViews(),
                profile.getCreatedAt(),
                profile.getExpiresAt(),
                profile.getHardExpiresAt()
        );
    }

}
