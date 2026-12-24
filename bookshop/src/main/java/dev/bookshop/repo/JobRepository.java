package dev.bookshop.repo;

import dev.bookshop.domain.Job;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;

public interface JobRepository extends JpaRepository<Job, Long> {

    /** -2 is the value of jakarta.persistence.Timeout.SKIP_LOCKED in the lock-timeout hint. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("select j from Job j where j.status = 'NEW' order by j.id")
    List<Job> lockNext(Limit limit);

    long countByStatus(String status);
}
