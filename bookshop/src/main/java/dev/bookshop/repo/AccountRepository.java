package dev.bookshop.repo;

import dev.bookshop.domain.Account;
import java.math.BigDecimal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountRepository extends JpaRepository<Account, Long> {

    /** One atomic statement: the database does the read-modify-write. */
    @Modifying
    @Query("update Account a set a.balance = a.balance + :amount where a.id = :id")
    int deposit(@Param("id") Long id, @Param("amount") BigDecimal amount);
}
