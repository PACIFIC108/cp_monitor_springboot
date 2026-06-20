package com.cpsubmission.monitor.controller;

import com.cpsubmission.monitor.dto.LoginRequestDto;
import com.cpsubmission.monitor.dto.SignupRequestDto;
import com.cpsubmission.monitor.dto.UserResponseDto;
import com.cpsubmission.monitor.security.UserPrincipal;
import com.cpsubmission.monitor.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> loginUser(@Valid @RequestBody LoginRequestDto dto, HttpServletResponse response) {
        UserResponseDto user = authService.login(dto, response);
        return ResponseEntity.ok(Map.of("message", "Login successful", "user", user));
    }

    @PostMapping("/signup")
    public ResponseEntity<Map<String, Object>> signupUser(@Valid @RequestBody SignupRequestDto dto, HttpServletResponse response) {
        UserResponseDto user = authService.signup(dto, response);
        return ResponseEntity.status(201).body(Map.of("message", "Signup successful", "user", user));
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logoutApp(HttpServletResponse response) {
        authService.logout(response);
        return ResponseEntity.ok(Map.of("message", "Logout successful"));
    }

    @PostMapping("/logoutUser")
    public ResponseEntity<Map<String, String>> logoutUser(HttpServletResponse response) {
        authService.logoutUser(response);
        return ResponseEntity.ok(Map.of("message", "Codeforces account disconnected"));
    }

    @GetMapping("/checkAuth")
    public ResponseEntity<Map<String, Object>> checkAuth(@AuthenticationPrincipal UserPrincipal principal) {
        UserResponseDto user = authService.checkAuth(principal);
        return ResponseEntity.ok(Map.of("user", user));
    }

    @GetMapping("/authLogin")
    public void authorizeUser(@AuthenticationPrincipal UserPrincipal principal, HttpServletResponse response) throws IOException {
        authService.authorizeUser(principal, response);
    }

    @GetMapping("/callback")
    public void callback(@RequestParam(required = false) String code,
                         @RequestParam(required = false) String state,
                         HttpServletRequest request,
                         HttpServletResponse response,
                         @AuthenticationPrincipal UserPrincipal principal) throws IOException {
        authService.callback(code, state, request, response, principal);
    }

    @GetMapping("/me")
    public ResponseEntity<?> verifyUser(@AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null || principal.getCodeforcesUser() == null) {
            return ResponseEntity.status(401).body(Map.of("message", "Codeforces account is not connected"));
        }
        return ResponseEntity.ok(principal.getCodeforcesUser());
    }
}
