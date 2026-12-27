package com.ticketflow.customerservice.repos;

import com.ticketflow.customerservice.entities.Customer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CustomerRepo extends JpaRepository<Customer, Long> {

    boolean existsByEmail(String email);

    Optional<Customer> findByKeycloakSubject(String keycloakSubject);

    boolean existsByKeycloakSubject(String keycloakSubject);

    @Query(value = """
            select * from customers c
            where cast(:query as varchar) is null
               or lower(c.first_name) like '%' || lower(cast(:query as varchar)) || '%'
               or lower(c.last_name) like '%' || lower(cast(:query as varchar)) || '%'
               or lower(c.email) like '%' || lower(cast(:query as varchar)) || '%'
               or lower(coalesce(c.phone, '')) like '%' || lower(cast(:query as varchar)) || '%'
            order by c.created_at desc, c.id desc
            """,
            countQuery = """
            select count(*) from customers c
            where cast(:query as varchar) is null
               or lower(c.first_name) like '%' || lower(cast(:query as varchar)) || '%'
               or lower(c.last_name) like '%' || lower(cast(:query as varchar)) || '%'
               or lower(c.email) like '%' || lower(cast(:query as varchar)) || '%'
               or lower(coalesce(c.phone, '')) like '%' || lower(cast(:query as varchar)) || '%'
            """,
            nativeQuery = true)
    Page<Customer> search(@Param("query") String query, Pageable pageable);
}
