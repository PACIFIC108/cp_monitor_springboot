package com.cpsubmission.monitor.repository;

import com.cpsubmission.monitor.model.CodeforcesProfile;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CodeforcesProfileRepository extends MongoRepository<CodeforcesProfile, String> {
    Optional<CodeforcesProfile> findBySubject(String subject);
    Optional<CodeforcesProfile> findByIdAndOwner(String id, String owner);
    Optional<CodeforcesProfile> findBySubjectAndOwner(String subject, String owner);
}
