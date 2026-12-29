package com.acadsight.backend.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Re-reads the account on every authenticated request, so roles cached in an old
 * session are never trusted. A deactivated account, or one whose credentials
 * changed since the session began, loses the session. Requests already running
 * are not interrupted.
 *
 * Deliberately not a @Component: Boot would register it a second time as a servlet filter.
 */
public class AccountStateFilter extends OncePerRequestFilter {

    private final AccountUserDetailsService accounts;

    public AccountStateFilter(AccountUserDetailsService accounts) {
        this.accounts = accounts;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        AcadSightPrincipal cached = CurrentUser.orNull();
        if (cached != null) {
            Optional<AcadSightPrincipal> fresh = accounts.findById(cached.getUserId())
                    .filter(p -> p.isEnabled() && p.getSecurityVersion() == cached.getSecurityVersion());
            if (fresh.isPresent()) {
                AcadSightPrincipal principal = fresh.get();
                principal.eraseCredentials();
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                        principal, null, principal.getAuthorities()));
                SecurityContextHolder.setContext(context);
            } else {
                SecurityContextHolder.clearContext();
                HttpSession session = request.getSession(false);
                if (session != null) {
                    session.invalidate();
                }
            }
        }
        chain.doFilter(request, response);
    }
}
