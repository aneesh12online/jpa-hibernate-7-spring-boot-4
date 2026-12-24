package dev.bookshop.repo;

import dev.bookshop.domain.CustomerOrder;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OrderRepository extends JpaRepository<CustomerOrder, Long> {

    @Query("select distinct o from CustomerOrder o join fetch o.customer join fetch o.lines l join fetch l.book")
    List<CustomerOrder> findAllWithLines();

    @Query("""
        select new dev.bookshop.repo.OrderRow(o.id, c.name, o.total, count(l))
        from CustomerOrder o join o.customer c left join o.lines l
        group by o.id, c.name, o.total
        order by o.id
        """)
    List<OrderRow> findRows();
}
