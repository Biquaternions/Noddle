package io.canvasmc.noodle.controller;

import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.exception.ErrorCode;
import io.canvasmc.noodle.model.response.UploadResponse;
import io.canvasmc.noodle.ratelimit.NotFoundLimiter;
import io.canvasmc.noodle.ratelimit.RateLimiter;
import io.canvasmc.noodle.security.authentication.AccountKind;
import io.canvasmc.noodle.security.authentication.AccountPrincipal;
import io.canvasmc.noodle.service.ProfileService;
import io.canvasmc.noodle.settings.NoodleSettings;
import io.canvasmc.noodle.types.ProfileContent;
import io.canvasmc.noodle.util.AddressUtil;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/profiles")
@NullMarked
@RequiredArgsConstructor
public class ProfileController {

    public static final String REPORT_MEDIA_TYPE = "application/x-amethyst-report";

    private static final MediaType REPORT_MEDIA = MediaType.parseMediaType(REPORT_MEDIA_TYPE);
    private static final String CACHE_CONTROL = "private, max-age=60";

    private final ProfileService profiles;
    private final RateLimiter limiter;
    private final NotFoundLimiter notFoundLimiter;

    @PostMapping(consumes = REPORT_MEDIA_TYPE)
    public ResponseEntity<UploadResponse> upload(
            final HttpServletRequest request,
            final @AuthenticationPrincipal @Nullable AccountPrincipal principal,
            final @RequestBody InputStreamResource body
    ) throws ApiException {
        final long length = request.getContentLengthLong();
        if (length < 0) {
            throw new ApiException(ErrorCode.LENGTH_REQUIRED,
                    "The upload has to declare its length in a Content-Length header");
        }
        final InetAddress address = AddressUtil.canonical(request.getRemoteAddr());
        final InputStream content;
        try {
            content = body.getInputStream();
        } catch (final IOException exception) {
            throw new UncheckedIOException(exception);
        }
        final Long userId = principal != null && principal.kind() == AccountKind.USER ? principal.id() : null;
        if (userId == null) {
            this.limiter.check(NoodleSettings.RATE_UPLOAD_ANONYMOUS, AddressUtil.subject(address));
        } else {
            this.limiter.check(NoodleSettings.RATE_UPLOAD_REGISTERED, principal.name());
        }
        final String key = this.profiles.upload(userId, address, length, content);
        return ResponseEntity.status(HttpStatus.CREATED).body(new UploadResponse(key));
    }

    @GetMapping("/{key}")
    public ResponseEntity<Resource> fetch(final HttpServletRequest request, final @PathVariable String key)
            throws ApiException {
        final String subject = AddressUtil.subject(AddressUtil.canonical(request.getRemoteAddr()));
        this.limiter.check(NoodleSettings.RATE_FETCH, subject);
        this.notFoundLimiter.check(subject);
        final ProfileContent content;
        try {
            content = this.profiles.fetch(key);
        } catch (final ApiException exception) {
            if (exception.code() == ErrorCode.NOT_FOUND) {
                this.notFoundLimiter.record(subject);
            }
            throw exception;
        }
        return ResponseEntity.ok()
                .contentType(REPORT_MEDIA)
                .contentLength(content.sizeBytes())
                .header(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL)
                .body(content.content());
    }

}
