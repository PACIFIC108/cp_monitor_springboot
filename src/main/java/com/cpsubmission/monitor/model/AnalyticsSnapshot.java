package com.cpsubmission.monitor.model;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.time.Instant;

@Document(collection = "analyticssnapshots")
public class AnalyticsSnapshot {

    @Id
    private String id;

    @Field(targetType = FieldType.OBJECT_ID)
    @Indexed
    private String user; // User ID

    @Field(targetType = FieldType.OBJECT_ID)
    @Indexed
    private String profile; // CodeforcesProfile ID

    private String handle;
    private Instant date;
    private String dayKey;
    private Integer solvedCount = 0;
    private Integer totalSubmissions = 0;
    private Integer judgedSubmissions = 0;
    private Integer acceptedSubmissions = 0;
    private Integer wrongAnswers = 0;
    private Double wrongAnswerRate = 0.0;
    private Integer rating;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUser() { return user; }
    public void setUser(String user) { this.user = user; }

    public String getProfile() { return profile; }
    public void setProfile(String profile) { this.profile = profile; }

    public String getHandle() { return handle; }
    public void setHandle(String handle) { this.handle = handle; }

    public Instant getDate() { return date; }
    public void setDate(Instant date) { this.date = date; }

    public String getDayKey() { return dayKey; }
    public void setDayKey(String dayKey) { this.dayKey = dayKey; }

    public Integer getSolvedCount() { return solvedCount; }
    public void setSolvedCount(Integer solvedCount) { this.solvedCount = solvedCount; }

    public Integer getTotalSubmissions() { return totalSubmissions; }
    public void setTotalSubmissions(Integer totalSubmissions) { this.totalSubmissions = totalSubmissions; }

    public Integer getJudgedSubmissions() { return judgedSubmissions; }
    public void setJudgedSubmissions(Integer judgedSubmissions) { this.judgedSubmissions = judgedSubmissions; }

    public Integer getAcceptedSubmissions() { return acceptedSubmissions; }
    public void setAcceptedSubmissions(Integer acceptedSubmissions) { this.acceptedSubmissions = acceptedSubmissions; }

    public Integer getWrongAnswers() { return wrongAnswers; }
    public void setWrongAnswers(Integer wrongAnswers) { this.wrongAnswers = wrongAnswers; }

    public Double getWrongAnswerRate() { return wrongAnswerRate; }
    public void setWrongAnswerRate(Double wrongAnswerRate) { this.wrongAnswerRate = wrongAnswerRate; }

    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
