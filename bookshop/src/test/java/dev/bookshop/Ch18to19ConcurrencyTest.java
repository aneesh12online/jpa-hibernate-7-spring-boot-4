package dev.bookshop;

import static org.assertj.core.api.Assertions.assertThat;

import dev.bookshop.domain.*;
import dev.bookshop.repo.*;
import dev.bookshop.service.JobQueue;
import dev.bookshop.service.StockService;
import dev.bookshop.support.IntegrationTest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import jakarta.persistence.Timeout;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;

class Ch18to19ConcurrencyTest extends IntegrationTest {

    @Autowired StockService stockService;
    @Autowired StockRepository stocks;
    @Autowired BookRepository books;
    @Autowired AccountRepository accounts;
    @Autowired ShiftRepository shifts;
    @Autowired JobRepository jobs;
    @Autowired JobQueue queue;
    @Autowired TransactionTemplate tx;
    @Autowired PlatformTransactionManager txManager;
    @Autowired EntityManager em;

    private Long stockFor(int quantity) {
        seed.catalogue(1, 1, 0);
        Long bookId = books.findAll().get(0).getId();
        stocks.save(new Stock(bookId, quantity));
        return bookId;
    }

    /** Runs the tasks at the same time and returns each outcome: null for success, else the exception. */
    private List<Throwable> runConcurrently(List<Callable<Void>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        try {
            List<Future<Void>> futures = pool.invokeAll(tasks);
            List<Throwable> outcomes = new ArrayList<>();
            for (Future<Void> f : futures) {
                try { f.get(); outcomes.add(null); } catch (ExecutionException e) { outcomes.add(e.getCause()); }
            }
            return outcomes;
        } finally {
            pool.shutdownNow();
        }
    }

    // ---- Chapter 18: optimistic locking ----

    @Test
    void optimisticLockDetectsTheSecondWriter() throws Exception {
        Long bookId = stockFor(10);
        CyclicBarrier bothHaveRead = new CyclicBarrier(2);
        Callable<Void> task = () -> {
            tx.executeWithoutResult(s -> {
                Stock stock = stocks.findById(bookId).orElseThrow();
                await(bothHaveRead);
                stock.remove(1);
            });
            return null;
        };
        List<Throwable> outcomes = runConcurrently(List.of(task, task));
        assertThat(outcomes).filteredOn(t -> t == null).hasSize(1);
        assertThat(outcomes).filteredOn(t -> t instanceof OptimisticLockingFailureException).hasSize(1);
        assertThat(jdbc.queryForObject("select quantity from stock", Integer.class)).isEqualTo(9);
    }

    @Test
    void retryingAfterAnOptimisticFailureEventuallyApplies() throws Exception {
        Long bookId = stockFor(10);
        List<Callable<Void>> tasks = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            tasks.add(() -> { stockService.takeWithRetry(bookId, 1, 10); return null; });
        }
        List<Throwable> outcomes = runConcurrently(tasks);
        assertThat(outcomes).containsOnlyNulls();
        assertThat(jdbc.queryForObject("select quantity from stock", Integer.class)).isEqualTo(6);
    }

    // ---- Chapter 18: pessimistic locking ----

    @Test
    void pessimisticLockMakesWritersQueueInsteadOfFail() throws Exception {
        Long bookId = stockFor(20);
        List<Callable<Void>> tasks = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            tasks.add(() -> { stockService.takePessimistic(bookId, 1); return null; });
        }
        assertThat(runConcurrently(tasks)).containsOnlyNulls();
        assertThat(jdbc.queryForObject("select quantity from stock", Integer.class)).isEqualTo(12);
    }

    @Test
    void lockTimeoutGivesUpInsteadOfWaitingForever() throws Exception {
        Long bookId = stockFor(5);
        CountDownLatch holding = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        Future<?> holder = pool.submit(() -> tx.executeWithoutResult(s -> {
            stocks.findForUpdate(bookId);
            holding.countDown();
            await(release);
        }));
        holding.await();
        Throwable failure = null;
        long start = System.nanoTime();
        try {
            tx.executeWithoutResult(s -> em.find(Stock.class, bookId, LockModeType.PESSIMISTIC_WRITE, Timeout.ms(300)));
        } catch (RuntimeException e) {
            failure = e;
        }
        long waitedMs = (System.nanoTime() - start) / 1_000_000;
        release.countDown();
        holder.get();
        pool.shutdown();
        System.out.println("LOCK TIMEOUT: " + failure.getClass().getName() + " after " + waitedMs + " ms");
        assertThat(failure).isInstanceOf(org.hibernate.exception.LockTimeoutException.class);
        assertThat(waitedMs).isLessThan(3000);
    }

    @Test
    void skipLockedLetsWorkersShareAQueueWithoutDuplicates() throws Exception {
        tx.executeWithoutResult(s -> {
            for (int i = 0; i < 100; i++) {
                jobs.save(new Job("job-" + i));
            }
        });
        List<Callable<Void>> workers = new ArrayList<>();
        for (int w = 1; w <= 4; w++) {
            String name = "worker-" + w;
            workers.add(() -> {
                while (queue.claimBatch(name, 5) > 0) { /* keep claiming */ }
                return null;
            });
        }
        assertThat(runConcurrently(workers)).containsOnlyNulls();
        assertThat(jobs.countByStatus("CLAIMED")).isEqualTo(100);
        assertThat(jdbc.queryForObject("select count(distinct id) from job where claimed_by is not null", Long.class))
                .isEqualTo(100);
    }

    // ---- Chapter 19: concurrency problems, reproduced ----

    @Test
    void lostUpdateWithReadModifyWriteAndItsFix() throws Exception {
        Account account = accounts.save(new Account("lena", new BigDecimal("100.00")));
        CyclicBarrier bothHaveRead = new CyclicBarrier(2);
        Callable<Void> readModifyWrite = () -> {
            tx.executeWithoutResult(s -> {
                BigDecimal balance = jdbc.queryForObject("select balance from account where id = ?", BigDecimal.class, account.getId());
                await(bothHaveRead);
                jdbc.update("update account set balance = ? where id = ?", balance.add(new BigDecimal("50")), account.getId());
            });
            return null;
        };
        assertThat(runConcurrently(List.of(readModifyWrite, readModifyWrite))).containsOnlyNulls();
        assertThat(jdbc.queryForObject("select balance from account", BigDecimal.class))
                .isEqualByComparingTo("150.00");               // 200 expected, one deposit lost

        Callable<Void> atomic = () -> {
            tx.executeWithoutResult(s -> accounts.deposit(account.getId(), new BigDecimal("50")));
            return null;
        };
        assertThat(runConcurrently(List.of(atomic, atomic))).containsOnlyNulls();
        assertThat(jdbc.queryForObject("select balance from account", BigDecimal.class))
                .isEqualByComparingTo("250.00");               // both deposits applied
    }

    private long onCallDoctors() { return shifts.countByOnCallTrue(); }

    private Callable<Void> goOffCall(String doctor, int isolation, CyclicBarrier barrier) {
        return () -> {
            TransactionTemplate template = new TransactionTemplate(txManager);
            template.setIsolationLevel(isolation);
            template.executeWithoutResult(s -> {
                long onCall = shifts.countByOnCallTrue();
                await(barrier);
                if (onCall >= 2) {
                    shifts.findAll().stream().filter(x -> x.getDoctor().equals(doctor)).forEach(x -> x.setOnCall(false));
                }
            });
            return null;
        };
    }

    @Test
    void writeSkewAtReadCommittedAndItsFixWithSerializable() throws Exception {
        shifts.saveAll(List.of(new Shift("alice", true), new Shift("bob", true)));
        CyclicBarrier barrier = new CyclicBarrier(2);
        List<Throwable> outcomes = runConcurrently(List.of(
                goOffCall("alice", TransactionDefinition.ISOLATION_READ_COMMITTED, barrier),
                goOffCall("bob", TransactionDefinition.ISOLATION_READ_COMMITTED, barrier)));
        assertThat(outcomes).containsOnlyNulls();
        assertThat(onCallDoctors()).isZero();                  // the rule "someone is always on call" is broken

        tx.executeWithoutResult(s -> shifts.findAll().forEach(x -> x.setOnCall(true)));
        CyclicBarrier barrier2 = new CyclicBarrier(2);
        List<Throwable> serializable = runConcurrently(List.of(
                goOffCall("alice", TransactionDefinition.ISOLATION_SERIALIZABLE, barrier2),
                goOffCall("bob", TransactionDefinition.ISOLATION_SERIALIZABLE, barrier2)));
        System.out.println("SERIALIZABLE outcomes: " + serializable);
        assertThat(serializable).filteredOn(t -> t != null).hasSize(1);
        assertThat(onCallDoctors()).isEqualTo(1);
    }

    @Test
    void deadlockFromOppositeLockOrderAndItsFix() throws Exception {
        Account a = accounts.save(new Account("a", BigDecimal.TEN));
        Account b = accounts.save(new Account("b", BigDecimal.TEN));
        CyclicBarrier barrier = new CyclicBarrier(2);
        Callable<Void> aThenB = () -> { lockBoth(a.getId(), b.getId(), barrier); return null; };
        Callable<Void> bThenA = () -> { lockBoth(b.getId(), a.getId(), barrier); return null; };
        List<Throwable> outcomes = runConcurrently(List.of(aThenB, bThenA));
        System.out.println("DEADLOCK outcomes: " + outcomes);
        assertThat(outcomes).filteredOn(t -> t != null).hasSize(1);

        // the fix: always lock in id order
        CyclicBarrier noWaiting = new CyclicBarrier(1);   // the second thread blocks on the first lock, so it can never meet a partner
        Callable<Void> ordered1 = () -> { lockBoth(a.getId(), b.getId(), noWaiting); return null; };
        Callable<Void> ordered2 = () -> { lockBoth(a.getId(), b.getId(), noWaiting); return null; };
        assertThat(runConcurrently(List.of(ordered1, ordered2))).containsOnlyNulls();
    }

    private void lockBoth(Long first, Long second, CyclicBarrier barrier) {
        tx.executeWithoutResult(s -> {
            em.find(Account.class, first, LockModeType.PESSIMISTIC_WRITE);
            await(barrier);
            em.find(Account.class, second, LockModeType.PESSIMISTIC_WRITE);
        });
    }

    private static void await(CyclicBarrier barrier) {
        try { barrier.await(5, TimeUnit.SECONDS); } catch (Exception e) { throw new IllegalStateException(e); }
    }

    private static void await(CountDownLatch latch) {
        try { latch.await(10, TimeUnit.SECONDS); } catch (InterruptedException e) { throw new IllegalStateException(e); }
    }
}
