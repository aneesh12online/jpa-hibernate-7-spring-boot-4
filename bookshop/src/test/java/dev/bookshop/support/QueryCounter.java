package dev.bookshop.support;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.springframework.stereotype.Component;

/** Counts the SQL statements Hibernate prepares, using Hibernate Statistics. */
@Component
public class QueryCounter {

    private final SessionFactory sessionFactory;

    public QueryCounter(EntityManagerFactory emf) {
        this.sessionFactory = emf.unwrap(SessionFactory.class);
    }

    public Statistics statistics() {
        return sessionFactory.getStatistics();
    }

    public void reset() {
        sessionFactory.getStatistics().clear();
    }

    public long count() {
        return sessionFactory.getStatistics().getPrepareStatementCount();
    }

    public void clearSecondLevelCache() {
        sessionFactory.getCache().evictAllRegions();
    }

    /** Runs the action and returns how many statements it prepared. */
    public long measure(Runnable action) {
        reset();
        action.run();
        return count();
    }
}
