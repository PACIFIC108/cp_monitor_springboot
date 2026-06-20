package com.cpsubmission.monitor.controller;

import com.cpsubmission.monitor.dto.AnalyticsResponseDto;
import com.cpsubmission.monitor.model.CodeforcesProfile;
import com.cpsubmission.monitor.model.User;
import com.cpsubmission.monitor.security.UserPrincipal;
import com.cpsubmission.monitor.service.AnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping
    public ResponseEntity<?> getAnalytics(@AuthenticationPrincipal UserPrincipal principal) {
        User user = principal.getUser();
        CodeforcesProfile profile = analyticsService.getActiveProfile(user);
        if (profile == null) {
            return ResponseEntity.status(409).body(Map.of("message", "Connect your Codeforces account to view analytics"));
        }
        AnalyticsResponseDto response = analyticsService.getAnalytics(user.getId(), profile.getId());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/sync")
    public ResponseEntity<?> syncAnalytics(@AuthenticationPrincipal UserPrincipal principal,
                                           @RequestBody(required = false) Map<String, Boolean> body) {
        User user = principal.getUser();
        CodeforcesProfile profile = analyticsService.getActiveProfile(user);
        if (profile == null) {
            return ResponseEntity.status(409).body(Map.of("message", "Connect your Codeforces account before syncing analytics"));
        }

        long lastSync = profile.getLastSyncedAt() != null ? profile.getLastSyncedAt().toEpochMilli() : 0L;
        boolean force = body != null && Boolean.TRUE.equals(body.get("force"));

        if (!force && (System.currentTimeMillis() - lastSync < 15L * 60L * 1000L)) {
            AnalyticsResponseDto response = analyticsService.getAnalytics(user.getId(), profile.getId());
            return ResponseEntity.ok(response);
        }

        AnalyticsResponseDto response = analyticsService.syncAnalytics(user.getId(), profile);
        return ResponseEntity.ok(response);
    }
}
