package dev.bookshop.domain;

import jakarta.persistence.*;

@Entity
public class Job {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "job_gen")
    @SequenceGenerator(name = "job_gen", sequenceName = "job_seq", allocationSize = 50)
    private Long id;

    @Column(nullable = false)
    private String payload;

    @Column(nullable = false)
    private String status = "NEW";

    @Column(name = "claimed_by")
    private String claimedBy;

    protected Job() { }

    public Job(String payload) { this.payload = payload; }

    public Long getId() { return id; }
    public String getPayload() { return payload; }
    public String getStatus() { return status; }
    public String getClaimedBy() { return claimedBy; }

    public void claim(String worker) {
        this.status = "CLAIMED";
        this.claimedBy = worker;
    }
}
