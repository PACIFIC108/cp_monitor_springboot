package com.cpsubmission.monitor.service;

import com.cpsubmission.monitor.exception.UpstreamException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

@Service
public class CodeforcesService {

    private final WebClient webClient;
    private final ObjectMapper objectMapper;
    private final AtomicLong lastRequestAt = new AtomicLong(0);

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Problem(Integer contestId, String problemsetName, String index, String name) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Submission(int id, String verdict, long creationTimeSeconds, Problem problem) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RatingChange(int contestId, String contestName, int rank, int oldRating, int newRating, long ratingUpdateTimeSeconds) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Profile(
            String handle,
            Integer rating,
            Integer maxRating,
            String rank,
            String maxRank,
            Integer friendOfCount,
            Integer contribution,
            String avatar,
            String titlePhoto
    ) {}

    public CodeforcesService(WebClient.Builder webClientBuilder,
                             ObjectMapper objectMapper,
                             @Value("${codeforces.issuer:https://codeforces.com}") String baseUrl) {
        this.webClient = webClientBuilder.baseUrl(baseUrl).build();
        this.objectMapper = objectMapper;
    }

    private synchronized <T> T executeRateLimited(Supplier<T> apiCall) {
        long now = System.currentTimeMillis();
        long timeSinceLast = now - lastRequestAt.get();
        long waitMs = 2100 - timeSinceLast;
        if (waitMs > 0) {
            try {
                Thread.sleep(waitMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("Rate limiter interrupted", e);
            }
        }
        try {
            return apiCall.get();
        } finally {
            lastRequestAt.set(System.currentTimeMillis());
        }
    }

    private JsonNode get(String path, String queryParamName, Object queryParamValue) {
        return executeRateLimited(() -> {
            try {
                return webClient.get()
                        .uri(uriBuilder -> uriBuilder.path(path).queryParam(queryParamName, queryParamValue).build())
                        .retrieve()
                        .bodyToMono(JsonNode.class)
                        .block();
            } catch (WebClientResponseException e) {
                String comment = "Codeforces request failed";
                try {
                    JsonNode errorBody = objectMapper.readTree(e.getResponseBodyAsString());
                    if (errorBody.has("comment")) {
                        comment = errorBody.get("comment").asText();
                    }
                } catch (Exception ignored) {}
                throw new UpstreamException(comment, e.getStatusCode().value());
            } catch (Exception e) {
                throw new UpstreamException(e.getMessage() != null ? e.getMessage() : "Connection to Codeforces failed", 502);
            }
        });
    }

    private JsonNode getWithMultipleParams(String path, String p1, Object v1, String p2, Object v2) {
        return executeRateLimited(() -> {
            try {
                return webClient.get()
                        .uri(uriBuilder -> uriBuilder.path(path)
                                .queryParam(p1, v1)
                                .queryParam(p2, v2)
                                .build())
                        .retrieve()
                        .bodyToMono(JsonNode.class)
                        .block();
            } catch (WebClientResponseException e) {
                String comment = "Codeforces request failed";
                try {
                    JsonNode errorBody = objectMapper.readTree(e.getResponseBodyAsString());
                    if (errorBody.has("comment")) {
                        comment = errorBody.get("comment").asText();
                    }
                } catch (Exception ignored) {}
                throw new UpstreamException(comment, e.getStatusCode().value());
            } catch (Exception e) {
                throw new UpstreamException(e.getMessage() != null ? e.getMessage() : "Connection to Codeforces failed", 502);
            }
        });
    }

    private JsonNode unwrap(JsonNode response) {
        if (response == null || !"OK".equalsIgnoreCase(response.path("status").asText())) {
            String comment = response != null && response.has("comment") ? response.get("comment").asText() : "Codeforces request failed";
            throw new UpstreamException(comment, 502);
        }
        return response.path("result");
    }

    public Profile getProfile(String handle) {
        JsonNode response = get("/api/user.info", "handles", handle);
        JsonNode result = unwrap(response);
        if (result.isArray() && !result.isEmpty()) {
            try {
                return objectMapper.treeToValue(result.get(0), Profile.class);
            } catch (Exception e) {
                throw new UpstreamException("Failed to parse profile payload", 500);
            }
        }
        throw new UpstreamException("Profile not found", 404);
    }

    public List<Submission> getRecentSubmissions(String handle, int count) {
        JsonNode response = getWithMultipleParams("/api/user.status", "handle", handle, "from", 1);
        // The endpoint is actually /api/user.status?handle=handle&from=1&count=count
        // Let's call it with count param specifically!
        return executeRateLimited(() -> {
            try {
                JsonNode res = webClient.get()
                        .uri(uriBuilder -> uriBuilder.path("/api/user.status")
                                .queryParam("handle", handle)
                                .queryParam("from", 1)
                                .queryParam("count", count)
                                .build())
                        .retrieve()
                        .bodyToMono(JsonNode.class)
                        .block();
                JsonNode result = unwrap(res);
                List<Submission> list = new ArrayList<>();
                if (result.isArray()) {
                    for (JsonNode node : result) {
                        list.add(objectMapper.treeToValue(node, Submission.class));
                    }
                }
                return list;
            } catch (WebClientResponseException e) {
                String comment = "Codeforces request failed";
                try {
                    JsonNode errorBody = objectMapper.readTree(e.getResponseBodyAsString());
                    if (errorBody.has("comment")) {
                        comment = errorBody.get("comment").asText();
                    }
                } catch (Exception ignored) {}
                throw new UpstreamException(comment, e.getStatusCode().value());
            } catch (Exception e) {
                throw new UpstreamException(e.getMessage() != null ? e.getMessage() : "Connection to Codeforces failed", 502);
            }
        });
    }

    public List<Submission> getSubmissionHistory(String handle) {
        return getRecentSubmissions(handle, 10000);
    }

    public List<RatingChange> getRatingHistory(String handle) {
        JsonNode response = get("/api/user.rating", "handle", handle);
        JsonNode result = unwrap(response);
        List<RatingChange> list = new ArrayList<>();
        if (result.isArray()) {
            for (JsonNode node : result) {
                try {
                    list.add(objectMapper.treeToValue(node, RatingChange.class));
                } catch (Exception ignored) {}
            }
        }
        return list;
    }
}
