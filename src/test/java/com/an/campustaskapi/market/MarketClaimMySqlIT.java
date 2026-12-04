package com.an.campustaskapi.market;

import com.an.campustaskapi.task.User;
import com.an.campustaskapi.task.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

// 显式 Maven -Dtest=MarketClaimMySqlIT 才运行；必须创建专用测试库，绝不使用业务库。
@SpringBootTest
class MarketClaimMySqlIT {
    @DynamicPropertySource
    static void mysql(DynamicPropertyRegistry registry) {
        // 测试密钥仅存在于本次 JVM，不使用或记录业务 JWT 密钥。
        byte[] secret = new byte[32];
        new java.security.SecureRandom().nextBytes(secret);
        registry.add("JWT_SECRET_BASE64", () -> Base64.getEncoder().encodeToString(secret));
        registry.add("spring.datasource.url", () -> "jdbc:mysql://127.0.0.1:3306/campustask_claim_test");
        registry.add("spring.datasource.username", () -> required("CAMPUS_CLAIM_TEST_USER"));
        registry.add("spring.datasource.password", () -> required("CAMPUS_CLAIM_TEST_PASSWORD"));
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "update");
        registry.add("spring.sql.init.mode", () -> "never");
        registry.add("spring.datasource.hikari.connection-init-sql", () -> "SET SESSION innodb_lock_wait_timeout=5");
    }

    private static String required(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) throw new IllegalStateException("Missing test environment variable: " + key);
        return value;
    }

    @Autowired MarketPostingService publish;
    @Autowired MarketClaimService claim;
    @Autowired MarketWorkflowService workflow;
    @Autowired MarketCatalogService catalog;
    @Autowired MarketPostingRepository postings;
    @Autowired MarketClaimRepository claims;
    @Autowired UserRepository users;
    @Autowired TransactionTemplate transactions;
    private final List<Long> createdUsers = new ArrayList<>();
    private Long postingId;
    private Long publisherId;

    private Long newUser() {
        Long id = users.save(new User(null, "it_" + UUID.randomUUID().toString().replace("-", ""), "test_only_hash")).getId();
        createdUsers.add(id);
        return id;
    }

    private void setup(int slots) {
        publisherId = newUser();
        postingId = publish.publish(new CreatePostingRequest("Claim concurrency IT", null, slots,
                LocalDateTime.now().plusDays(1)), publisherId).id();
    }

    private List<Boolean> race(List<Long> ids) throws Exception {
        return raceActions(ids.stream().<Runnable>map(id -> () -> claim.claim(postingId, id)).toList());
    }

    private List<Boolean> raceActions(List<Runnable> actions) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(actions.size());
        CountDownLatch ready = new CountDownLatch(actions.size());
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();
        try {
            for (Runnable action : actions) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Start gate timed out");
                    try {
                        action.run(); // 通过 Spring 事务代理，每个线程使用独立事务。
                        return true;
                    } catch (MarketClaimException ex) {
                        if (ex.getStatus() != HttpStatus.CONFLICT) throw ex;
                        return false;
                    }
                }));
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            List<Boolean> results = new ArrayList<>();
            for (Future<Boolean> f : futures) results.add(f.get(20, TimeUnit.SECONDS));
            return results;
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(20, TimeUnit.SECONDS), "Worker did not terminate");
        }
    }

    private void assertInvariant(List<Boolean> outcomes, int successes, int remaining) {
        assertEquals((long) successes, outcomes.stream().filter(Boolean::booleanValue).count());
        assertEquals((long) successes, claims.countByPosting_Id(postingId));
        assertEquals(remaining, postings.findById(postingId).orElseThrow().getRemainingSlots());
    }

    @Test void twoUsersRaceForLastSlot() throws Exception {
        setup(1);
        assertInvariant(race(List.of(newUser(), newUser())), 1, 0);
    }

    @Test void sameUserConcurrentRequestsCannotClaimTwice() throws Exception {
        setup(2);
        Long user = newUser();
        assertInvariant(race(List.of(user, user)), 1, 1);
    }

    @Test void sixUsersRaceForThreeSlots() throws Exception {
        setup(3);
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < 6; i++) ids.add(newUser());
        assertInvariant(race(ids), 3, 0);
    }

    @Test void rollbackRestoresSlotAndRemovesClaim() {
        setup(1);
        Long user = newUser();
        assertThrows(IllegalStateException.class, () -> transactions.executeWithoutResult(status -> {
            claim.claim(postingId, user); // 加入外层事务。
            throw new IllegalStateException("Deliberate test rollback");
        }));
        assertInvariant(List.of(), 0, 1);
    }

    @Test void cancelRestoresSlotAndAnotherUserCanClaim() {
        setup(1);
        Long user = newUser();
        Long claimId = claim.claim(postingId, user).id();
        assertEquals(ClaimStatus.CANCELLED, workflow.cancel(postingId, claimId, user).status());
        assertEquals(HttpStatus.CONFLICT, assertThrows(MarketClaimException.class,
                () -> workflow.cancel(postingId, claimId, user)).getStatus());
        assertEquals(1, catalog.detail(postingId).remainingSlots());
        assertEquals(HttpStatus.CONFLICT, assertThrows(MarketClaimException.class,
                () -> claim.claim(postingId, user)).getStatus());
        claim.claim(postingId, newUser());
        assertEquals(0, catalog.detail(postingId).remainingSlots());
        assertEquals(2, claims.countByPosting_Id(postingId)); // 包括历史取消记录。
    }

    @Test void submitRejectResubmitApprovePersistsAcrossTransactions() {
        setup(1);
        Long user = newUser();
        Long claimId = claim.claim(postingId, user).id();
        workflow.submit(postingId, claimId, user, new SubmitClaimRequest("first"));
        workflow.review(postingId, claimId, publisherId, new ReviewClaimRequest(false, "revise"));
        workflow.submit(postingId, claimId, user, new SubmitClaimRequest("second"));
        workflow.review(postingId, claimId, publisherId, new ReviewClaimRequest(true, "ok"));
        MarketClaimDetails result = workflow.mine(postingId, user);
        assertEquals(ClaimStatus.APPROVED, result.status());
        assertEquals("second", result.submissionText());
        assertEquals("ok", result.reviewNote());
        assertEquals(0, catalog.detail(postingId).remainingSlots());
        assertEquals(1, workflow.list(postingId, publisherId, 0, 20).totalElements());
    }

    @Test void concurrentCancelAndSubmitHaveExactlyOneWinner() throws Exception {
        setup(1);
        Long user = newUser();
        Long claimId = claim.claim(postingId, user).id();
        List<Boolean> outcomes = raceActions(List.of(
                () -> workflow.cancel(postingId, claimId, user),
                () -> workflow.submit(postingId, claimId, user, new SubmitClaimRequest("done"))));
        assertEquals(1L, outcomes.stream().filter(Boolean::booleanValue).count());
        MarketClaimDetails result = workflow.mine(postingId, user);
        assertTrue(result.status() == ClaimStatus.CANCELLED || result.status() == ClaimStatus.SUBMITTED);
        assertEquals(result.status() == ClaimStatus.CANCELLED ? 1 : 0, catalog.detail(postingId).remainingSlots());
        assertEquals(1, claims.countByPosting_Id(postingId));
    }

    @Test void concurrentReviewsCannotBothSucceed() throws Exception {
        setup(1);
        Long user = newUser();
        Long claimId = claim.claim(postingId, user).id();
        workflow.submit(postingId, claimId, user, new SubmitClaimRequest("done"));
        List<Boolean> outcomes = raceActions(List.of(
                () -> workflow.review(postingId, claimId, publisherId, new ReviewClaimRequest(true, "ok")),
                () -> workflow.review(postingId, claimId, publisherId, new ReviewClaimRequest(false, "revise"))));
        assertEquals(1L, outcomes.stream().filter(Boolean::booleanValue).count());
        ClaimStatus result = workflow.mine(postingId, user).status();
        assertTrue(result == ClaimStatus.APPROVED || result == ClaimStatus.REJECTED);
        assertEquals(0, catalog.detail(postingId).remainingSlots());
    }

    @AfterEach void cleanup() {
        // 仅清理此测试创建的记录，不删除数据库或其他用户的数据。
        if (postingId != null) {
            claims.deleteByPosting_Id(postingId);
            postings.deleteById(postingId);
        }
        for (Long id : createdUsers) users.deleteById(id);
    }
}
