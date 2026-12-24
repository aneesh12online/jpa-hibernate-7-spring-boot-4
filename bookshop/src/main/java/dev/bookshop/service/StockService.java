package dev.bookshop.service;

import dev.bookshop.domain.Stock;
import dev.bookshop.repo.StockRepository;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class StockService {

    private final StockRepository stocks;
    private final TransactionTemplate tx;

    public StockService(StockRepository stocks, TransactionTemplate tx) {
        this.stocks = stocks;
        this.tx = tx;
    }

    /** Optimistic: reads without locking, relies on @Version to detect a conflicting update. */
    @Transactional
    public void takeOptimistic(Long bookId, int amount) {
        stocks.findById(bookId).orElseThrow().remove(amount);
    }

    /** Pessimistic: select ... for update makes concurrent callers queue up. */
    @Transactional
    public void takePessimistic(Long bookId, int amount) {
        stocks.findForUpdate(bookId).orElseThrow().remove(amount);
    }

    /** Retry loop around a fresh transaction per attempt. Each retry re-reads the current row. */
    public int takeWithRetry(Long bookId, int amount, int maxAttempts) {
        for (int attempt = 1; ; attempt++) {
            try {
                tx.executeWithoutResult(status -> stocks.findById(bookId).orElseThrow().remove(amount));
                return attempt;
            } catch (OptimisticLockingFailureException e) {
                if (attempt >= maxAttempts) {
                    throw e;
                }
            }
        }
    }
}
