package com.cpsubmission.monitor.service;

import com.cpsubmission.monitor.dto.AnalyticsResponseDto;
import com.cpsubmission.monitor.model.AnalyticsSnapshot;
import com.cpsubmission.monitor.model.CodeforcesProfile;
import com.cpsubmission.monitor.model.ContestResult;
import com.cpsubmission.monitor.model.User;
import com.cpsubmission.monitor.repository.AnalyticsSnapshotRepository;
import com.cpsubmission.monitor.repository.CodeforcesProfileRepository;
import com.cpsubmission.monitor.repository.ContestResultRepository;
import com.cpsubmission.monitor.repository.UserRepository;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.BulkOperations.BulkMode;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.ZoneOffset;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AnalyticsService {

    private final MongoTemplate mongoTemplate;
    private final AnalyticsSnapshotRepository analyticsSnapshotRepository;
    private final ContestResultRepository contestResultRepository;
    private final CodeforcesProfileRepository codeforcesProfileRepository;
    private final UserRepository userRepository;
    private final CodeforcesService codeforcesService;

    // Concurrency lock map to prevent parallel sync requests for the same profile
    private final ConcurrentHashMap<String, AnalyticsResponseDto> syncLocks = new ConcurrentHashMap<>();

    public AnalyticsService(MongoTemplate mongoTemplate,
                            AnalyticsSnapshotRepository analyticsSnapshotRepository,
                            ContestResultRepository contestResultRepository,
                            CodeforcesProfileRepository codeforcesProfileRepository,
                            UserRepository userRepository,
                            CodeforcesService codeforcesService) {
        this.mongoTemplate = mongoTemplate;
        this.analyticsSnapshotRepository = analyticsSnapshotRepository;
        this.contestResultRepository = contestResultRepository;
        this.codeforcesProfileRepository = codeforcesProfileRepository;
        this.userRepository = userRepository;
        this.codeforcesService = codeforcesService;
    }

    private String dayKey(long seconds) {
        return DateTimeFormatter.ISO_LOCAL_DATE
                .withZone(ZoneOffset.UTC)
                .format(Instant.ofEpochSecond(seconds));
    }

    private String problemKey(CodeforcesService.Problem problem) {
        if (problem == null) return "unknown:unknown";
        Object contestOrSet = problem.contestId() != null ? problem.contestId()
                : (problem.problemsetName() != null ? problem.problemsetName() : "unknown");
        String indexOrName = problem.index() != null ? problem.index()
                : (problem.name() != null ? problem.name() : "unknown");
        return contestOrSet + ":" + indexOrName;
    }

    private boolean isJudged(String verdict) {
        return verdict != null && !verdict.isEmpty() && !"TESTING".equalsIgnoreCase(verdict);
    }

    private List<AnalyticsSnapshot> buildSnapshots(List<CodeforcesService.Submission> submissions,
                                                   List<CodeforcesService.RatingChange> ratings) {
        Map<String, Integer> ratingByDay = new HashMap<>();
        for (CodeforcesService.RatingChange rating : ratings) {
            ratingByDay.put(dayKey(rating.ratingUpdateTimeSeconds()), rating.newRating());
        }

        List<CodeforcesService.Submission> ordered = new ArrayList<>(submissions);
        ordered.sort(Comparator.comparingLong(CodeforcesService.Submission::creationTimeSeconds));

        Set<String> solved = new HashSet<>();
        LinkedHashMap<String, AnalyticsSnapshot> daily = new LinkedHashMap<>();

        int totalSubmissions = 0;
        int judgedSubmissions = 0;
        int acceptedSubmissions = 0;
        int wrongAnswers = 0;
        Integer currentRating = null;

        for (CodeforcesService.Submission submission : ordered) {
            String key = dayKey(submission.creationTimeSeconds());
            totalSubmissions += 1;

            if (isJudged(submission.verdict())) {
                judgedSubmissions += 1;
            }
            if ("OK".equalsIgnoreCase(submission.verdict())) {
                acceptedSubmissions += 1;
                solved.add(problemKey(submission.problem()));
            }
            if ("WRONG_ANSWER".equalsIgnoreCase(submission.verdict())) {
                wrongAnswers += 1;
            }
            if (ratingByDay.containsKey(key)) {
                currentRating = ratingByDay.get(key);
            }

            AnalyticsSnapshot snapshot = new AnalyticsSnapshot();
            snapshot.setDayKey(key);
            snapshot.setDate(Instant.parse(key + "T00:00:00.000Z"));
            snapshot.setSolvedCount(solved.size());
            snapshot.setTotalSubmissions(totalSubmissions);
            snapshot.setJudgedSubmissions(judgedSubmissions);
            snapshot.setAcceptedSubmissions(acceptedSubmissions);
            snapshot.setWrongAnswers(wrongAnswers);

            double rate = judgedSubmissions > 0
                    ? Math.round(((double) wrongAnswers / judgedSubmissions) * 10000.0) / 100.0
                    : 0.0;
            snapshot.setWrongAnswerRate(rate);
            snapshot.setRating(currentRating);

            daily.put(key, snapshot);
        }

        List<AnalyticsSnapshot> resultList = new ArrayList<>(daily.values());
        if (resultList.size() > 365) {
            return resultList.subList(resultList.size() - 365, resultList.size());
        }
        return resultList;
    }

    public AnalyticsResponseDto getAnalytics(String userId, String profileId) {
        List<AnalyticsSnapshot> snapshots = analyticsSnapshotRepository.findByUserAndProfileOrderByDateAsc(userId, profileId);
        List<ContestResult> contests = contestResultRepository.findByUserAndProfileOrderByRatedAtAsc(userId, profileId);
        CodeforcesProfile profile = codeforcesProfileRepository.findByIdAndOwner(profileId, userId).orElse(null);

        AnalyticsSnapshot latestSnapshot = snapshots.isEmpty() ? null : snapshots.get(snapshots.size() - 1);
        ContestResult latestContest = contests.isEmpty() ? null : contests.get(contests.size() - 1);

        AnalyticsResponseDto response = new AnalyticsResponseDto();
        response.setHandle(profile != null ? profile.getHandle() : null);
        response.setProfileId(profileId);
        response.setLastSyncedAt(profile != null ? profile.getLastSyncedAt() : null);

        AnalyticsResponseDto.SummaryDto summary = new AnalyticsResponseDto.SummaryDto();
        summary.setSolvedCount(latestSnapshot != null ? latestSnapshot.getSolvedCount() : 0);
        summary.setWrongAnswerRate(latestSnapshot != null ? latestSnapshot.getWrongAnswerRate() : 0.0);
        summary.setTotalSubmissions(latestSnapshot != null ? latestSnapshot.getTotalSubmissions() : 0);
        summary.setContests(contests.size());

        Integer rating = null;
        if (latestContest != null && latestContest.getNewRating() != null) {
            rating = latestContest.getNewRating();
        } else if (latestSnapshot != null && latestSnapshot.getRating() != null) {
            rating = latestSnapshot.getRating();
        }
        summary.setRating(rating);
        summary.setLatestRank(latestContest != null ? latestContest.getRank() : null);

        response.setSummary(summary);
        response.setSnapshots(snapshots);
        response.setContests(contests);

        return response;
    }

    public AnalyticsResponseDto syncAnalytics(String userId, CodeforcesProfile profile) {
        String lockKey = profile.getId();

        // Implement double-checked locking using a synchronized block to avoid concurrent duplicate sync operations.
        synchronized (syncLocks) {
            if (syncLocks.containsKey(lockKey)) {
                return syncLocks.get(lockKey);
            }
        }

        try {
            AnalyticsResponseDto result = performSync(userId, profile);
            synchronized (syncLocks) {
                syncLocks.put(lockKey, result);
            }
            return result;
        } finally {
            synchronized (syncLocks) {
                syncLocks.remove(lockKey);
            }
        }
    }

    private AnalyticsResponseDto performSync(String userId, CodeforcesProfile linkedProfile) {
        CodeforcesService.Profile cfProfile = codeforcesService.getProfile(linkedProfile.getHandle());
        List<CodeforcesService.Submission> submissions = codeforcesService.getSubmissionHistory(cfProfile.handle());
        List<CodeforcesService.RatingChange> ratings = codeforcesService.getRatingHistory(cfProfile.handle());

        List<AnalyticsSnapshot> snapshots = buildSnapshots(submissions, ratings);

        if (!snapshots.isEmpty()) {
            BulkOperations bulkOps = mongoTemplate.bulkOps(BulkMode.UNORDERED, AnalyticsSnapshot.class);
            for (AnalyticsSnapshot snapshot : snapshots) {
                Query query = new Query(Criteria.where("profile").is(linkedProfile.getId())
                        .and("dayKey").is(snapshot.getDayKey()));
                Update update = new Update()
                        .set("user", userId)
                        .set("profile", linkedProfile.getId())
                        .set("handle", cfProfile.handle())
                        .set("date", snapshot.getDate())
                        .set("dayKey", snapshot.getDayKey())
                        .set("solvedCount", snapshot.getSolvedCount())
                        .set("totalSubmissions", snapshot.getTotalSubmissions())
                        .set("judgedSubmissions", snapshot.getJudgedSubmissions())
                        .set("acceptedSubmissions", snapshot.getAcceptedSubmissions())
                        .set("wrongAnswers", snapshot.getWrongAnswers())
                        .set("wrongAnswerRate", snapshot.getWrongAnswerRate())
                        .set("rating", snapshot.getRating());
                bulkOps.upsert(query, update);
            }
            bulkOps.execute();
        }

        if (!ratings.isEmpty()) {
            BulkOperations bulkOps = mongoTemplate.bulkOps(BulkMode.UNORDERED, ContestResult.class);
            for (CodeforcesService.RatingChange contest : ratings) {
                Query query = new Query(Criteria.where("profile").is(linkedProfile.getId())
                        .and("contestId").is(contest.contestId()));
                Update update = new Update()
                        .set("user", userId)
                        .set("profile", linkedProfile.getId())
                        .set("handle", cfProfile.handle())
                        .set("contestId", contest.contestId())
                        .set("contestName", contest.contestName())
                        .set("rank", contest.rank())
                        .set("oldRating", contest.oldRating())
                        .set("newRating", contest.newRating())
                        .set("ratingChange", contest.newRating() - contest.oldRating())
                        .set("ratedAt", Instant.ofEpochSecond(contest.ratingUpdateTimeSeconds()));
                bulkOps.upsert(query, update);
            }
            bulkOps.execute();
        }

        Instant syncedAt = Instant.now();

        // Save CodeforcesProfile update
        linkedProfile.setHandle(cfProfile.handle());
        linkedProfile.setRating(cfProfile.rating());
        linkedProfile.setMaxRating(cfProfile.maxRating());
        linkedProfile.setRank(cfProfile.rank());
        linkedProfile.setMaxRank(cfProfile.maxRank());
        linkedProfile.setFriendOfCount(cfProfile.friendOfCount());
        linkedProfile.setContribution(cfProfile.contribution());
        linkedProfile.setAvatar(cfProfile.avatar());
        linkedProfile.setTitlePhoto(cfProfile.titlePhoto());
        linkedProfile.setLastSyncedAt(syncedAt);
        codeforcesProfileRepository.save(linkedProfile);

        // Save User update
        User user = userRepository.findById(userId).orElse(null);
        if (user != null) {
            user.setActiveCodeforcesProfile(linkedProfile.getId());
            if (user.getCodeforces() == null) {
                user.setCodeforces(new User.CodeforcesInfo());
            }
            user.getCodeforces().setHandle(cfProfile.handle());
            user.getCodeforces().setLastSyncedAt(syncedAt);
            userRepository.save(user);
        }

        return getAnalytics(userId, linkedProfile.getId());
    }

    public CodeforcesProfile getActiveProfile(User user) {
        if (user == null) return null;
        CodeforcesProfile profile = null;
        if (user.getActiveCodeforcesProfile() != null) {
            profile = codeforcesProfileRepository.findByIdAndOwner(user.getActiveCodeforcesProfile(), user.getId()).orElse(null);
        }
        if (profile == null && user.getCodeforces() != null && user.getCodeforces().getSubject() != null) {
            profile = codeforcesProfileRepository.findBySubjectAndOwner(user.getCodeforces().getSubject(), user.getId()).orElse(null);
            if (profile != null) {
                user.setActiveCodeforcesProfile(profile.getId());
                userRepository.save(user);
            }
        }
        return profile;
    }
}
