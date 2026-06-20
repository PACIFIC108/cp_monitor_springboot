package com.cpsubmission.monitor.repository;

import com.cpsubmission.monitor.model.AnalyticsSnapshot;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AnalyticsSnapshotRepository extends MongoRepository<AnalyticsSnapshot, String> {
    List<AnalyticsSnapshot> findByUserAndProfileOrderByDateAsc(String user, String profile);
}
