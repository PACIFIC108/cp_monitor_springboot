package com.cpsubmission.monitor.controller;

import com.cpsubmission.monitor.security.UserPrincipal;
import com.cpsubmission.monitor.service.CodeforcesService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

@RestController
@RequestMapping("/api/codeforces")
public class CodeforcesController {

    private final CodeforcesService codeforcesService;

    private static final Set<String> FINAL_VERDICTS = Set.of(
            "OK",
            "WRONG_ANSWER",
            "TIME_LIMIT_EXCEEDED",
            "MEMORY_LIMIT_EXCEEDED",
            "COMPILATION_ERROR",
            "RUNTIME_ERROR",
            "IDLENESS_LIMIT_EXCEEDED",
            "SECURITY_VIOLATED",
            "CRASHED",
            "INPUT_PREPARATION_CRASHED",
            "CHALLENGED",
            "SKIPPED",
            "FAILED",
            "PARTIAL"
    );

    public CodeforcesController(CodeforcesService codeforcesService) {
        this.codeforcesService = codeforcesService;
    }

    @GetMapping("/profile/{handle}")
    public ResponseEntity<?> getProfile(@PathVariable String handle) {
        String trimmed = handle != null ? handle.trim() : "";
        if (trimmed.isEmpty() || trimmed.length() > 50) {
            return ResponseEntity.status(400).body(Map.of("message", "Enter a valid Codeforces handle"));
        }
        CodeforcesService.Profile profile = codeforcesService.getProfile(trimmed);
        return ResponseEntity.ok(profile);
    }

    @GetMapping(value = "/monitor", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter monitor(@AuthenticationPrincipal UserPrincipal principal,
                               @RequestHeader(value = "Last-Event-ID", required = false) String lastEventIdHeader) {
        if (principal == null || principal.getCodeforcesUser() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Codeforces account is not connected");
        }
        String handle = (String) principal.getCodeforcesUser().get("handle");

        SseEmitter emitter = new SseEmitter(-1L);
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        AtomicBoolean stopped = new AtomicBoolean(false);

        Runnable cleanup = () -> {
            if (stopped.compareAndSet(false, true)) {
                scheduler.shutdown();
            }
        };

        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> cleanup.run());

        // Spawn background polling task
        scheduler.submit(() -> {
            Set<Integer> announced = new ConcurrentHashSet<>();
            Set<Integer> pendingAtStart = new ConcurrentHashSet<>();
            AtomicLong baselineId = new AtomicLong(0);

            long lastEventId = 0;
            if (lastEventIdHeader != null && !lastEventIdHeader.trim().isEmpty()) {
                try {
                    lastEventId = Long.parseLong(lastEventIdHeader.trim());
                } catch (NumberFormatException ignored) {}
            }

            final long finalLastEventId = lastEventId;

            try {
                List<CodeforcesService.Submission> initial = codeforcesService.getRecentSubmissions(handle, 20);
                long maxId = initial.stream().mapToLong(CodeforcesService.Submission::id).max().orElse(0L);
                long calculatedBaseline = finalLastEventId > 0 ? finalLastEventId : maxId;
                baselineId.set(calculatedBaseline);

                for (CodeforcesService.Submission submission : initial) {
                    if (FINAL_VERDICTS.contains(submission.verdict().toUpperCase())
                            && (finalLastEventId == 0 || submission.id() <= finalLastEventId)) {
                        announced.add(submission.id());
                    } else {
                        pendingAtStart.add(submission.id());
                    }
                }

                emitter.send(SseEmitter.event()
                        .name("ready")
                        .data(Map.of("handle", handle, "message", "Monitoring started")));

            } catch (Exception e) {
                try {
                    emitter.send(SseEmitter.event()
                            .name("monitor-error")
                            .data(Map.of("message", e.getMessage() != null ? e.getMessage() : "Could not start monitoring")));
                    emitter.complete();
                } catch (Exception ignored) {}
                cleanup.run();
                return;
            }

            // Heartbeat emitter (every 15 seconds)
            scheduler.scheduleAtFixedRate(() -> {
                if (stopped.get()) return;
                try {
                    emitter.send(SseEmitter.event().comment("heartbeat"));
                } catch (Exception e) {
                    cleanup.run();
                }
            }, 15, 15, TimeUnit.SECONDS);

            // Polling task (scheduled repeat logic)
            Runnable pollTask = new Runnable() {
                @Override
                public void run() {
                    if (stopped.get()) return;
                    try {
                        List<CodeforcesService.Submission> submissions = codeforcesService.getRecentSubmissions(handle, 20);
                        List<CodeforcesService.Submission> completed = new ArrayList<>();
                        for (CodeforcesService.Submission s : submissions) {
                            if (FINAL_VERDICTS.contains(s.verdict().toUpperCase())
                                    && !announced.contains(s.id())
                                    && (s.id() > baselineId.get() || pendingAtStart.contains(s.id()))) {
                                completed.add(s);
                            }
                        }
                        completed.sort(Comparator.comparingInt(CodeforcesService.Submission::id));

                        for (CodeforcesService.Submission submission : completed) {
                            announced.add(submission.id());
                            pendingAtStart.remove(submission.id());
                            emitter.send(SseEmitter.event()
                                    .id(String.valueOf(submission.id()))
                                    .name("verdict")
                                    .data(Map.of(
                                            "id", submission.id(),
                                            "verdict", submission.verdict(),
                                            "creationTimeSeconds", submission.creationTimeSeconds(),
                                            "problem", submission.problem()
                                    )));
                        }
                    } catch (Exception e) {
                        try {
                            emitter.send(SseEmitter.event()
                                    .name("monitor-error")
                                    .data(Map.of("message", e.getMessage() != null ? e.getMessage() : "Codeforces polling failed; retrying")));
                        } catch (Exception ignored) {}
                    } finally {
                        if (!stopped.get()) {
                            scheduler.schedule(this, 7, TimeUnit.SECONDS);
                        }
                    }
                }
            };

            scheduler.schedule(pollTask, 2, TimeUnit.SECONDS);
        });

        return emitter;
    }

    private static class ConcurrentHashSet<T> extends AbstractSet<T> {
        private final Map<T, Boolean> map = new ConcurrentHashMap<>();

        @Override
        public boolean add(T t) {
            return map.put(t, Boolean.TRUE) == null;
        }

        @Override
        public boolean remove(Object o) {
            return map.remove(o) != null;
        }

        @Override
        public boolean contains(Object o) {
            return map.containsKey(o);
        }

        @Override
        public Iterator<T> iterator() {
            return map.keySet().iterator();
        }

        @Override
        public int size() {
            return map.size();
        }
    }
}
