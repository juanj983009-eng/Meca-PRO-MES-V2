package com.mecapro.mes.config;

import com.mecapro.mes.error.ApiProblemFactory;
import com.mecapro.mes.error.ProblemCode;
import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.application.CustomUserDetailsService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

public class SessionAuthorityRevalidationFilter extends OncePerRequestFilter {

    private final CustomUserDetailsService userDetailsService;
    private final ApiProblemFactory problemFactory;

    public SessionAuthorityRevalidationFilter(
            CustomUserDetailsService userDetailsService,
            ApiProblemFactory problemFactory) {
        this.userDetailsService = userDetailsService;
        this.problemFactory = problemFactory;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        Authentication existingAuth = SecurityContextHolder.getContext().getAuthentication();
        if (existingAuth == null
                || !existingAuth.isAuthenticated()
                || !(existingAuth.getPrincipal() instanceof AppUserDetails currentDetails)) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            AppUserDetails freshDetails = userDetailsService.loadActiveUserById(currentDetails.getId());
            // Request-scoped SecurityContext: never mutates or saves back into the shared HttpSession context
            SecurityContext freshContext = SecurityContextHolder.createEmptyContext();
            freshContext.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                    freshDetails,
                    existingAuth.getCredentials(),
                    freshDetails.getAuthorities()
            ));
            SecurityContextHolder.setContext(freshContext);
        } catch (UsernameNotFoundException | DisabledException ex) {
            SecurityContextHolder.clearContext();
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            problemFactory.writeResponse(
                    request,
                    response,
                    HttpStatus.UNAUTHORIZED,
                    ProblemCode.UNAUTHENTICATED,
                    "Authentication session is no longer active"
            );
            return;
        } catch (RuntimeException ex) {
            // Do not retain stale permissions and do not invalidate session as non-existent user on DB outage
            SecurityContextHolder.clearContext();
            problemFactory.writeResponse(
                    request,
                    response,
                    HttpStatus.SERVICE_UNAVAILABLE,
                    ProblemCode.SERVICE_UNAVAILABLE,
                    "Authentication state could not be verified. Please retry."
            );
            return;
        }

        filterChain.doFilter(request, response);
    }
}
