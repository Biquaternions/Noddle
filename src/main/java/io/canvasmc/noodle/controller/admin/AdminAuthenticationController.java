package io.canvasmc.noodle.controller.admin;

import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.model.request.AdminLoginRequest;
import io.canvasmc.noodle.model.request.ChangePasswordRequest;
import io.canvasmc.noodle.security.AccountSessions;
import io.canvasmc.noodle.security.authentication.AccountKind;
import io.canvasmc.noodle.security.authentication.AccountPrincipal;
import io.canvasmc.noodle.service.AdminService;
import io.canvasmc.noodle.util.AddressUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/admin/authentication")
@NullMarked
@RequiredArgsConstructor
public class AdminAuthenticationController {

    private final AdminService admins;
    private final AccountSessions sessions;

    @PostMapping("/login")
    public ResponseEntity<Void> login(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final @Valid @RequestBody AdminLoginRequest login
    ) throws ApiException {
        final long id = this.admins.login(login.username(), login.password(),
                AddressUtil.canonical(request.getRemoteAddr()));
        this.sessions.start(request, response, new AccountPrincipal(AccountKind.ADMIN, id));
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(
            final @AuthenticationPrincipal AccountPrincipal principal,
            final @Valid @RequestBody ChangePasswordRequest change
    ) throws ApiException {
        this.admins.changeOwnPassword(principal.id(), change.current(), change.replacement());
        return ResponseEntity.noContent().build();
    }

}
