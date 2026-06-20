package com.cpsubmission.monitor.config;

import org.bson.Document;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.CompoundIndexDefinition;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;

@Configuration
public class MongoConfig implements ApplicationListener<ApplicationReadyEvent> {

    private final MongoTemplate mongoTemplate;

    public MongoConfig(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        // CodeforcesProfile unique index on owner and subject
        IndexOperations profileIndexOps = mongoTemplate.indexOps("codeforcesprofiles");
        profileIndexOps.ensureIndex(new CompoundIndexDefinition(
                new Document("owner", 1).append("subject", 1)
        ).unique());

        // AnalyticsSnapshot partial unique index on profile and dayKey
        IndexOperations snapshotIndexOps = mongoTemplate.indexOps("analyticssnapshots");
        snapshotIndexOps.ensureIndex(new CompoundIndexDefinition(
                new Document("profile", 1).append("dayKey", 1)
        ).unique().partial(PartialIndexFilter.of(new Document("profile", new Document("$type", "objectId")))));

        // ContestResult partial unique index on profile and contestId
        IndexOperations contestIndexOps = mongoTemplate.indexOps("contestresults");
        contestIndexOps.ensureIndex(new CompoundIndexDefinition(
                new Document("profile", 1).append("contestId", 1)
        ).unique().partial(PartialIndexFilter.of(new Document("profile", new Document("$type", "objectId")))));
    }
}
