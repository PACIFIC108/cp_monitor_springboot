package com.cpsubmission.monitor.model;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.time.Instant;

@Document(collection = "codeforcesprofiles")
public class CodeforcesProfile {

    @Id
    private String id;

    @Field(targetType = FieldType.OBJECT_ID)
    @Indexed
    private String owner; // User ID

    @Indexed(unique = true)
    private String subject;

    private String handle;
    private Integer rating;
    private Integer maxRating;
    private String rank;
    private String maxRank;
    private Integer friendOfCount;
    private Integer contribution;
    private String avatar;
    private String titlePhoto;
    private Instant linkedAt = Instant.now();
    private Instant lastSyncedAt;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public String getHandle() { return handle; }
    public void setHandle(String handle) { this.handle = handle; }

    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }

    public Integer getMaxRating() { return maxRating; }
    public void setMaxRating(Integer maxRating) { this.maxRating = maxRating; }

    public String getRank() { return rank; }
    public void setRank(String rank) { this.rank = rank; }

    public String getMaxRank() { return maxRank; }
    public void setMaxRank(String maxRank) { this.maxRank = maxRank; }

    public Integer getFriendOfCount() { return friendOfCount; }
    public void setFriendOfCount(Integer friendOfCount) { this.friendOfCount = friendOfCount; }

    public Integer getContribution() { return contribution; }
    public void setContribution(Integer contribution) { this.contribution = contribution; }

    public String getAvatar() { return avatar; }
    public void setAvatar(String avatar) { this.avatar = avatar; }

    public String getTitlePhoto() { return titlePhoto; }
    public void setTitlePhoto(String titlePhoto) { this.titlePhoto = titlePhoto; }

    public Instant getLinkedAt() { return linkedAt; }
    public void setLinkedAt(Instant linkedAt) { this.linkedAt = linkedAt; }

    public Instant getLastSyncedAt() { return lastSyncedAt; }
    public void setLastSyncedAt(Instant lastSyncedAt) { this.lastSyncedAt = lastSyncedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
