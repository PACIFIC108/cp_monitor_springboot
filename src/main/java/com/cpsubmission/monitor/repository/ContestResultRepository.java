package com.cpsubmission.monitor.repository;

import com.cpsubmission.monitor.model.ContestResult;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ContestResultRepository extends MongoRepository<ContestResult, String> {
    List<ContestResult> findByUserAndProfileOrderByRatedAtAsc(String user, String profile);
}
