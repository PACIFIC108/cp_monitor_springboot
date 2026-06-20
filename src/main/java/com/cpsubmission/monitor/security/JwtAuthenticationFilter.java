package com.cpsubmission.monitor.security;

import com.cpsubmission.monitor.model.User;
import com.cpsubmission.monitor.repository.UserRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtProvider jwtProvider;
    private final UserRepository userRepository;

    public JwtAuthenticationFilter(JwtProvider jwtProvider, UserRepository userRepository) {
        this.jwtProvider = jwtProvider;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String token = getCookieValue(request, "token");
        if (token != null) {
            Claims appClaims = jwtProvider.parseToken(token);
            if (appClaims != null && "app".equals(appClaims.get("type"))) {
                String userId = (String) appClaims.get("userId");
                User user = userRepository.findById(userId).orElse(null);
                if (user != null) {
                    Map<String, Object> codeforcesUser = null;
                    String sessionToken = getCookieValue(request, "session");
                    if (sessionToken != null) {
                        Claims cfClaims = jwtProvider.parseToken(sessionToken);
                        if (cfClaims != null && "codeforces".equals(cfClaims.get("type"))) {
                            codeforcesUser = new HashMap<>(cfClaims);
                        }
                    }

                    UserPrincipal principal = new UserPrincipal(user, codeforcesUser);
                    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                            principal, null, Collections.emptyList());
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
        }

        filterChain.doFilter(request, response);
    }

    private String getCookieValue(HttpServletRequest request, String name) {
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (cookie.getName().equals(name)) {
                    return cookie.getValue();
                }
            }
        }
        return null;
    }
}
