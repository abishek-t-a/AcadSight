package com.acadsight.backend.controller;

import com.acadsight.backend.dto.AccountResponse;
import com.acadsight.backend.dto.ChangePasswordRequest;
import com.acadsight.backend.dto.LoginRequest;
import com.acadsight.backend.security.AcadSightPrincipal;
import com.acadsight.backend.security.AccountUserDetailsService;
import com.acadsight.backend.security.CurrentUser;
import com.acadsight.backend.security.SessionSignIn;
import com.acadsight.backend.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Logout is handled by the security filter chain: POST /api/auth/logout. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final AccountUserDetailsService accounts;
    private final SessionSignIn sessionSignIn;
    private final AuthService authService;

    public AuthController(AuthenticationManager authenticationManager, AccountUserDetailsService accounts,
                          SessionSignIn sessionSignIn, AuthService authService) {
        this.authenticationManager = authenticationManager;
        this.accounts = accounts;
        this.sessionSignIn = sessionSignIn;
        this.authService = authService;
    }

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("headerName", token.getHeaderName(), "token", token.getToken());
    }

    @PostMapping("/login")
    public AccountResponse login(@Valid @RequestBody LoginRequest request,
                                 HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.getEmail(), request.getPassword()));
        sessionSignIn.signIn(authentication, httpRequest, httpResponse);
        return authService.describe((AcadSightPrincipal) authentication.getPrincipal());
    }

    /** Also the lightweight heartbeat: any authenticated request refreshes the inactivity timeout. */
    @GetMapping("/me")
    public AccountResponse me() {
        return authService.describe(CurrentUser.require());
    }

    /** Revokes every other session of the user and replaces this one. */
    @PostMapping("/password")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request,
                                               HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        Long userId = CurrentUser.require().getUserId();
        authService.changePassword(userId, request);

        AcadSightPrincipal fresh = accounts.findById(userId).orElseThrow();
        fresh.eraseCredentials();
        sessionSignIn.signIn(
                UsernamePasswordAuthenticationToken.authenticated(fresh, null, fresh.getAuthorities()),
                httpRequest, httpResponse);
        return ResponseEntity.noContent().build();
    }
}
