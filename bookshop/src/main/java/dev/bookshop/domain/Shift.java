package dev.bookshop.domain;

import jakarta.persistence.*;

@Entity
public class Shift {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "shift_gen")
    @SequenceGenerator(name = "shift_gen", sequenceName = "shift_seq", allocationSize = 50)
    private Long id;

    @Column(nullable = false)
    private String doctor;

    @Column(name = "on_call")
    private boolean onCall;

    protected Shift() { }

    public Shift(String doctor, boolean onCall) {
        this.doctor = doctor;
        this.onCall = onCall;
    }

    public Long getId() { return id; }
    public String getDoctor() { return doctor; }
    public boolean isOnCall() { return onCall; }
    public void setOnCall(boolean onCall) { this.onCall = onCall; }
}
