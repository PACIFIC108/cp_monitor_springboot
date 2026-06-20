package com.cpsubmission.monitor.service;

import com.cpsubmission.monitor.dto.LoginRequestDto;
import com.cpsubmission.monitor.dto.SignupRequestDto;
import com.cpsubmission.monitor.dto.UserResponseDto;
import com.cpsubmission.monitor.exception.UpstreamException;
import com.cpsubmission.monitor.model.CodeforcesProfile;
import com.cpsubmission.monitor.model.ContestResult;
import com.cpsubmission.monitor.model.AnalyticsSnapshot;
import com.cpsubmission.monitor.model.User;
import com.cpsubmission.monitor.repository.CodeforcesProfileRepository;
import com.cpsubmission.monitor.repository.UserRepository;
import com.cpsubmission.monitor.security.JwtProvider;
import com.cpsubmission.monitor.security.UserPrincipal;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final CodeforcesProfileRepository codeforcesProfileRepository;
    private final JwtProvider jwtProvider;
    private final OpenIdService openIdService;
    private final CodeforcesService codeforcesService;
    private final PasswordEncoder passwordEncoder;
    private final MongoTemplate mongoTemplate;
    private final WebClient webClient;

    @Value("${cross.site.cookies:false}")
    private boolean crossSiteCookies;

    @Value("${cookie.domain:}")
    private String cookieDomain;

    @Value("${client.url}")
    private String clientUrl;

    @Value("${codeforces.clientId}")
    private String cfClientId;

    @Value("${codeforces.clientSecret}")
    private String cfClientSecret;

    @Value("${codeforces.redirectUri}")
    private String cfRedirectUri;

    public AuthService(UserRepository userRepository,
                       CodeforcesProfileRepository codeforcesProfileRepository,
                       JwtProvider jwtProvider,
                       OpenIdService openIdService,
                       CodeforcesService codeforcesService,
                       PasswordEncoder passwordEncoder,
                       MongoTemplate mongoTemplate,
                       WebClient.Builder webClientBuilder) {
        this.userRepository = userRepository;
        this.codeforcesProfileRepository = codeforcesProfileRepository;
        this.jwtProvider = jwtProvider;
        this.openIdService = openIdService;
        this.codeforcesService = codeforcesService;
        this.passwordEncoder = passwordEncoder;
        this.mongoTemplate = mongoTemplate;
        this.webClient = webClientBuilder.build();
    }

    private void setCookie(HttpServletResponse response, String name, String value, long maxAgeSeconds) {
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(crossSiteCookies)
                .sameSite(crossSiteCookies ? "None" : "Lax")
                .path("/")
                .maxAge(maxAgeSeconds);

        if (cookieDomain != null && !cookieDomain.trim().isEmpty()) {
            builder.domain(cookieDomain.trim());
        }

        response.addHeader(HttpHeaders.SET_COOKIE, builder.build().toString());
    }

    private void clearCookie(HttpServletResponse response, String name) {
        setCookie(response, name, "", 0);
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

    public UserResponseDto login(LoginRequestDto dto, HttpServletResponse response) {
        String username = dto.userName() != null ? dto.userName().trim().toLowerCase() : "";
        String password = dto.password() != null ? dto.password() : "";

        if (username.isEmpty() || password.isEmpty()) {
            throw new UpstreamException("Username and password are required", 400);
        }

        User user = userRepository.findByUserName(username)
                .orElseThrow(() -> new UpstreamException("Wrong username or password", 401));

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new UpstreamException("Wrong username or password", 401);
        }

        String token = jwtProvider.generateAppToken(user.getId());
        setCookie(response, "token", token, 10 * 60 * 60); // 10 hours

        return UserResponseDto.fromEntity(user);
    }

    public UserResponseDto signup(SignupRequestDto dto, HttpServletResponse response) {
        String email = dto.email() != null ? dto.email().trim().toLowerCase() : "";
        String username = dto.userName() != null ? dto.userName().trim().toLowerCase() : "";
        String password = dto.password() != null ? dto.password() : "";

        if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new UpstreamException("Enter a valid email address", 400);
        }
        if (!username.matches("^[a-z0-9_]{3,30}$")) {
            throw new UpstreamException("Username must be 3-30 characters and contain only letters, numbers, or underscores", 400);
        }
        if (!password.matches("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,72}$")) {
            throw new UpstreamException("Password must be 8-72 characters with uppercase, lowercase, and a number", 400);
        }

        Optional<User> existing = userRepository.findByUserNameOrEmail(username, email);
        if (existing.isPresent()) {
            String field = existing.get().getEmail().equalsIgnoreCase(email) ? "Email" : "Username";
            throw new UpstreamException(field + " is already taken", 409);
        }

        User user = new User();
        user.setEmail(email);
        user.setUserName(username);
        user.setPassword(passwordEncoder.encode(password));

        user = userRepository.save(user);

        String token = jwtProvider.generateAppToken(user.getId());
        setCookie(response, "token", token, 10 * 60 * 60); // 10 hours

        return UserResponseDto.fromEntity(user);
    }

    public void logout(HttpServletResponse response) {
        clearCookie(response, "token");
        clearCookie(response, "session");
    }

    public void logoutUser(HttpServletResponse response) {
        clearCookie(response, "session");
    }

    public UserResponseDto checkAuth(UserPrincipal principal) {
        if (principal == null) {
            throw new UpstreamException("Not authorized", 401);
        }
        return UserResponseDto.fromEntity(principal.getUser());
    }

    public void authorizeUser(UserPrincipal principal, HttpServletResponse response) throws IOException {
        if (cfClientId == null || cfClientId.isEmpty() || cfClientSecret == null || cfClientSecret.isEmpty() || cfRedirectUri == null || cfRedirectUri.isEmpty()) {
            response.setStatus(503);
            response.setContentType("application/json");
            response.getWriter().write("{\"message\": \"Codeforces OAuth is not configured\"}");
            return;
        }

        JsonNode metadata = openIdService.getMetadata();
        String authEndpoint = metadata.path("authorization_endpoint").asText();

        SecureRandom random = new SecureRandom();
        byte[] stateBytes = new byte[16];
        byte[] nonceBytes = new byte[16];
        random.nextBytes(stateBytes);
        random.nextBytes(nonceBytes);

        StringBuilder stateHex = new StringBuilder();
        for (byte b : stateBytes) {
            stateHex.append(String.format("%02x", b));
        }
        StringBuilder nonceHex = new StringBuilder();
        for (byte b : nonceBytes) {
            nonceHex.append(String.format("%02x", b));
        }

        String state = stateHex.toString();
        String nonce = nonceHex.toString();

        setCookie(response, "oauth_state", state, 10 * 60); // 10 minutes
        setCookie(response, "oauth_nonce", nonce, 10 * 60); // 10 minutes

        String authUrl = authEndpoint + "?response_type=code&scope=openid&client_id=" + cfClientId
                + "&redirect_uri=" + URLEncoder.encode(cfRedirectUri, StandardCharsets.UTF_8)
                + "&state=" + state + "&nonce=" + nonce;

        response.sendRedirect(authUrl);
    }

    public void callback(String code, String state, HttpServletRequest request, HttpServletResponse response, UserPrincipal principal) throws IOException {
        String savedState = getCookieValue(request, "oauth_state");
        if (code == null || state == null || savedState == null || !state.equals(savedState)) {
            response.sendError(400, "Invalid OAuth callback");
            return;
        }

        String savedNonce = getCookieValue(request, "oauth_nonce");
        JsonNode metadata = openIdService.getMetadata();
        String tokenEndpoint = metadata.path("token_endpoint").asText();

        Map<String, String> tokenRequest = new HashMap<>();
        tokenRequest.put("grant_type", "authorization_code");
        tokenRequest.put("code", code);
        tokenRequest.put("client_id", cfClientId);
        tokenRequest.put("client_secret", cfClientSecret);
        tokenRequest.put("redirect_uri", cfRedirectUri);

        JsonNode tokenResponse;
        try {
            tokenResponse = webClient.post()
                    .uri(tokenEndpoint)
                    .header(HttpHeaders.CONTENT_TYPE, "application/x-www-form-urlencoded")
                    .bodyValue(new org.springframework.util.LinkedMultiValueMap<String, String>() {{
                        setAll(tokenRequest);
                    }})
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .block();
        } catch (Exception e) {
            response.sendError(502, "Codeforces token request failed");
            return;
        }

        String idToken = tokenResponse != null ? tokenResponse.path("id_token").asText() : "";
        if (idToken.isEmpty()) {
            response.sendError(502, "Codeforces did not return an ID token");
            return;
        }

        JsonNode claims = openIdService.verifyIdToken(idToken, savedNonce);
        String handle = claims.path("handle").asText();
        String sub = claims.path("sub").asText();

        if (handle.isEmpty() || sub.isEmpty()) {
            response.sendError(502, "Codeforces token is missing required identity claims");
            return;
        }

        CodeforcesService.Profile profile = codeforcesService.getProfile(handle);
        Optional<CodeforcesProfile> existingProfile = codeforcesProfileRepository.findBySubject(sub);
        if (existingProfile.isPresent() && !existingProfile.get().getOwner().equals(principal.getUser().getId())) {
            response.setStatus(409);
            response.setContentType("text/plain");
            response.getWriter().write("This Codeforces account is already linked to another account");
            return;
        }

        CodeforcesProfile targetProfile;
        if (existingProfile.isPresent()) {
            targetProfile = existingProfile.get();
        } else {
            targetProfile = new CodeforcesProfile();
            targetProfile.setOwner(principal.getUser().getId());
            targetProfile.setSubject(sub);
        }

        targetProfile.setHandle(profile.handle());
        targetProfile.setRating(profile.rating());
        targetProfile.setMaxRating(profile.maxRating());
        targetProfile.setRank(profile.rank());
        targetProfile.setMaxRank(profile.maxRank());
        targetProfile.setFriendOfCount(profile.friendOfCount());
        targetProfile.setContribution(profile.contribution());
        targetProfile.setAvatar(profile.avatar());
        targetProfile.setTitlePhoto(profile.titlePhoto());
        targetProfile.setLastSyncedAt(Instant.now());

        targetProfile = codeforcesProfileRepository.save(targetProfile);

        // Update profile associations
        String finalProfileId = targetProfile.getId();
        mongoTemplate.updateMulti(
                new Query(Criteria.where("user").is(principal.getUser().getId())
                        .and("profile").exists(false)
                        .and("handle").is(profile.handle())),
                new Update().set("profile", finalProfileId),
                AnalyticsSnapshot.class
        );
        mongoTemplate.updateMulti(
                new Query(Criteria.where("user").is(principal.getUser().getId())
                        .and("profile").exists(false)
                        .and("handle").is(profile.handle())),
                new Update().set("profile", finalProfileId),
                ContestResult.class
        );

        User user = principal.getUser();
        if (user.getCodeforces() == null) {
            user.setCodeforces(new User.CodeforcesInfo());
        }
        user.getCodeforces().setSubject(sub);
        user.getCodeforces().setHandle(profile.handle());
        if (user.getCodeforces().getLinkedAt() == null) {
            user.getCodeforces().setLinkedAt(Instant.now());
        }
        user.setActiveCodeforcesProfile(finalProfileId);
        userRepository.save(user);

        Map<String, Object> sessionProfile = new HashMap<>();
        sessionProfile.put("handle", profile.handle());
        sessionProfile.put("rating", profile.rating());
        sessionProfile.put("maxRating", profile.maxRating());
        sessionProfile.put("rank", profile.rank());
        sessionProfile.put("maxRank", profile.maxRank());
        sessionProfile.put("friendOfCount", profile.friendOfCount());
        sessionProfile.put("contribution", profile.contribution());
        sessionProfile.put("avatar", profile.avatar());
        sessionProfile.put("titlePhoto", profile.titlePhoto());
        sessionProfile.put("subject", sub);

        String sessionToken = jwtProvider.generateCodeforcesToken(sessionProfile);
        setCookie(response, "session", sessionToken, 7 * 24 * 60 * 60); // 7 days

        clearCookie(response, "oauth_state");
        clearCookie(response, "oauth_nonce");

        response.sendRedirect(clientUrl + "/app");
    }
}
