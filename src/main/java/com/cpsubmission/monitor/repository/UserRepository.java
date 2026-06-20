package com.cpsubmission.monitor.repository;

import com.cpsubmission.monitor.model.User;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends MongoRepository<User, String> {
    Optional<User> findByUserName(String userName);
    Optional<User> findByEmail(String email);
    Optional<User> findByUserNameOrEmail(String userName, String email);

    @Query("{ 'codeforces.subject': ?0 }")
    Optional<User> findByCodeforcesSubject(String subject);
}
