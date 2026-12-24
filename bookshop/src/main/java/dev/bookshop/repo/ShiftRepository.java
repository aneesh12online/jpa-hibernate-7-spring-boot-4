package dev.bookshop.repo;

import dev.bookshop.domain.Shift;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShiftRepository extends JpaRepository<Shift, Long> {
    long countByOnCallTrue();
}
