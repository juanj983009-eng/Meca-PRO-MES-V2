package com.mecapro.mes.identity.application;

import com.mecapro.mes.identity.api.dto.LoginRequest;
import com.mecapro.mes.identity.api.dto.LoginResponse;
import com.mecapro.mes.identity.api.dto.UserDto;
import com.mecapro.mes.identity.api.dto.UserScopeDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final org.springframework.security.web.csrf.CookieCsrfTokenRepository csrfTokenRepository;

    public AuthService(AuthenticationManager authenticationManager,
                       SecurityContextRepository securityContextRepository,
                       org.springframework.security.web.csrf.CookieCsrfTokenRepository csrfTokenRepository) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.csrfTokenRepository = csrfTokenRepository;
    }

    public LoginResponse login(LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        Authentication authentication = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(request.username(), request.password())
        );

        // Protect against session fixation: change session ID if session exists, or create new session
        HttpSession session;
        if (httpRequest.getSession(false) != null) {
            httpRequest.changeSessionId();
            session = httpRequest.getSession(false);
        } else {
            session = httpRequest.getSession(true);
        }

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        // Rotate and emit new CSRF token upon login
        org.springframework.security.web.csrf.CsrfToken newCsrfToken = csrfTokenRepository.generateToken(httpRequest);
        csrfTokenRepository.saveToken(newCsrfToken, httpRequest, httpResponse);
        httpRequest.setAttribute(org.springframework.security.web.csrf.CsrfToken.class.getName(), newCsrfToken);

        AppUserDetails userDetails = (AppUserDetails) authentication.getPrincipal();

        // Emit JSESSIONID cookie
        jakarta.servlet.http.Cookie sessionServletCookie = new jakarta.servlet.http.Cookie("JSESSIONID", session.getId());
        sessionServletCookie.setPath("/");
        sessionServletCookie.setHttpOnly(true);
        httpResponse.addCookie(sessionServletCookie);

        ResponseCookie jsessionCookie = ResponseCookie.from("JSESSIONID", session.getId())
            .path("/")
            .httpOnly(true)
            .sameSite("Lax")
            .build();
        httpResponse.addHeader(HttpHeaders.SET_COOKIE, jsessionCookie.toString());

        return new LoginResponse(toUserDto(userDetails));
    }

    public LoginResponse getCurrentUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated() || !(authentication.getPrincipal() instanceof AppUserDetails userDetails)) {
            throw new AuthenticationCredentialsNotFoundException("User is not authenticated");
        }
        return new LoginResponse(toUserDto(userDetails));
    }

    public void logout(HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        SecurityContextHolder.clearContext();
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            session.invalidate();
        }

        // Clear CSRF token repository
        csrfTokenRepository.saveToken(null, httpRequest, httpResponse);

        jakarta.servlet.http.Cookie clearSessionServletCookie = new jakarta.servlet.http.Cookie("JSESSIONID", "");
        clearSessionServletCookie.setPath("/");
        clearSessionServletCookie.setMaxAge(0);
        clearSessionServletCookie.setHttpOnly(true);
        httpResponse.addCookie(clearSessionServletCookie);

        jakarta.servlet.http.Cookie clearXsrfServletCookie = new jakarta.servlet.http.Cookie("XSRF-TOKEN", "");
        clearXsrfServletCookie.setPath("/");
        clearXsrfServletCookie.setMaxAge(0);
        clearXsrfServletCookie.setHttpOnly(false);
        httpResponse.addCookie(clearXsrfServletCookie);

        ResponseCookie clearJsession = ResponseCookie.from("JSESSIONID", "")
            .path("/")
            .maxAge(0)
            .httpOnly(true)
            .sameSite("Lax")
            .build();

        ResponseCookie clearXsrf = ResponseCookie.from("XSRF-TOKEN", "")
            .path("/")
            .maxAge(0)
            .httpOnly(false)
            .sameSite("Lax")
            .build();

        httpResponse.addHeader(HttpHeaders.SET_COOKIE, clearJsession.toString());
        httpResponse.addHeader(HttpHeaders.SET_COOKIE, clearXsrf.toString());
    }

    public UserDto toUserDto(AppUserDetails userDetails) {
        return new UserDto(
            userDetails.getId(),
            userDetails.getUsername(),
            userDetails.getWorkerName(),
            new ArrayList<>(userDetails.getRoles()),
            new ArrayList<>(userDetails.getPermissions()),
            userDetails.getScopes()
        );
    }
}
