package com.cpsubmission.monitor.dto;

import com.cpsubmission.monitor.model.AnalyticsSnapshot;
import com.cpsubmission.monitor.model.ContestResult;

import java.time.Instant;
import java.util.List;

public class AnalyticsResponseDto {
    private String handle;
    private String profileId;
    private Instant lastSyncedAt;
    private SummaryDto summary;
    private List<AnalyticsSnapshot> snapshots;
    private List<ContestResult> contests;

    public static class SummaryDto {
        private Integer solvedCount = 0;
        private Double wrongAnswerRate = 0.0;
        private Integer totalSubmissions = 0;
        private Integer contests = 0;
        private Integer rating;
        private Integer latestRank;

        // Getters and Setters
        public Integer getSolvedCount() { return solvedCount; }
        public void setSolvedCount(Integer solvedCount) { this.solvedCount = solvedCount; }

        public Double getWrongAnswerRate() { return wrongAnswerRate; }
        public void setWrongAnswerRate(Double wrongAnswerRate) { this.wrongAnswerRate = wrongAnswerRate; }

        public Integer getTotalSubmissions() { return totalSubmissions; }
        public void setTotalSubmissions(Integer totalSubmissions) { this.totalSubmissions = totalSubmissions; }

        public Integer getContests() { return contests; }
        public void setContests(Integer contests) { this.contests = contests; }

        public Integer getRating() { return rating; }
        public void setRating(Integer rating) { this.rating = rating; }

        public Integer getLatestRank() { return latestRank; }
        public void setLatestRank(Integer latestRank) { this.latestRank = latestRank; }
    }

    // Getters and Setters
    public String getHandle() { return handle; }
    public void setHandle(String handle) { this.handle = handle; }

    public String getProfileId() { return profileId; }
    public void setProfileId(String profileId) { this.profileId = profileId; }

    public Instant getLastSyncedAt() { return lastSyncedAt; }
    public void setLastSyncedAt(Instant lastSyncedAt) { this.lastSyncedAt = lastSyncedAt; }

    public SummaryDto getSummary() { return summary; }
    public void setSummary(SummaryDto summary) { this.summary = summary; }

    public List<AnalyticsSnapshot> getSnapshots() { return snapshots; }
    public void setSnapshots(List<AnalyticsSnapshot> snapshots) { this.snapshots = snapshots; }

    public List<ContestResult> getContests() { return contests; }
    public void setContests(List<ContestResult> contests) { this.contests = contests; }
}
