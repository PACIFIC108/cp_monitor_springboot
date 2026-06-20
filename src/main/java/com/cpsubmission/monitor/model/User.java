package com.cpsubmission.monitor.model;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "users")
public class User {

    @Id
    private String id;

    @Indexed(unique = true)
    private String userName;

    @Indexed(unique = true)
    private String email;

    private String password;

    private CodeforcesInfo codeforces;

    private String activeCodeforcesProfile;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;

    public static class CodeforcesInfo {
        @Indexed(unique = true, sparse = true)
        private String subject;
        private String handle;
        private Instant linkedAt;
        private Instant lastSyncedAt;

        // Getters and Setters
        public String getSubject() { return subject; }
        public void setSubject(String subject) { this.subject = subject; }

        public String getHandle() { return handle; }
        public void setHandle(String handle) { this.handle = handle; }

        public Instant getLinkedAt() { return linkedAt; }
        public void setLinkedAt(Instant linkedAt) { this.linkedAt = linkedAt; }

        public Instant getLastSyncedAt() { return lastSyncedAt; }
        public void setLastSyncedAt(Instant lastSyncedAt) { this.lastSyncedAt = lastSyncedAt; }
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public CodeforcesInfo getCodeforces() { return codeforces; }
    public void setCodeforces(CodeforcesInfo codeforces) { this.codeforces = codeforces; }

    public String getActiveCodeforcesProfile() { return activeCodeforcesProfile; }
    public void setActiveCodeforcesProfile(String activeCodeforcesProfile) { this.activeCodeforcesProfile = activeCodeforcesProfile; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
