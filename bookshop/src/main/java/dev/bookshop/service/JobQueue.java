package dev.bookshop.service;

import dev.bookshop.domain.Job;
import dev.bookshop.repo.JobRepository;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobQueue {

    private final JobRepository jobs;

    public JobQueue(JobRepository jobs) {
        this.jobs = jobs;
    }

    /** Claims up to batchSize jobs that no other worker has locked. Returns how many it claimed. */
    @Transactional
    public int claimBatch(String worker, int batchSize) {
        List<Job> batch = jobs.lockNext(Limit.of(batchSize));
        batch.forEach(job -> job.claim(worker));
        return batch.size();
    }
}
