package com.ticketflow.notificationservice.repos;

import com.ticketflow.notificationservice.entities.NotificationLog;
import com.ticketflow.notificationservice.entities.NotificationChannel;
import com.ticketflow.notificationservice.entities.NotificationStatus;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/**
 * Dépôt JPA pour la table {@code notification_log}.
 */
public interface NotificationLogRepo extends JpaRepository<NotificationLog, Long> {

    /**
     * Recherche un enregistrement par l'identifiant d'événement de domaine.
     * Utilisé pour la déduplication idempotente des messages Kafka.
     *
     * @param eventId UUID de l'événement de domaine
     * @return l'enregistrement s'il existe
     */
    Optional<NotificationLog> findByEventId(String eventId);

    Optional<NotificationLog> findByIdAndOwnerSubject(Long id, String ownerSubject);

    Optional<NotificationLog> findByEventIdAndOwnerSubject(String eventId, String ownerSubject);

    List<NotificationLog> findAllByOwnerSubject(String ownerSubject);

    @Query(value = """
            select * from notification_log n
            where (cast(:status as varchar) is null or n.status = cast(:status as varchar))
              and (cast(:channel as varchar) is null or n.channel = cast(:channel as varchar))
              and (cast(:query as varchar) is null
                   or lower(n.subject) like '%' || lower(cast(:query as varchar)) || '%'
                   or lower(n.aggregate_id) like '%' || lower(cast(:query as varchar)) || '%'
                   or lower(n.recipient) like '%' || lower(cast(:query as varchar)) || '%'
                   or lower(n.content) like '%' || lower(cast(:query as varchar)) || '%'
                   or lower(n.event_id) like '%' || lower(cast(:query as varchar)) || '%')
            order by n.created_at desc, n.id desc
            """,
            countQuery = """
            select count(*) from notification_log n
            where (cast(:status as varchar) is null or n.status = cast(:status as varchar))
              and (cast(:channel as varchar) is null or n.channel = cast(:channel as varchar))
              and (cast(:query as varchar) is null
                   or lower(n.subject) like '%' || lower(cast(:query as varchar)) || '%'
                   or lower(n.aggregate_id) like '%' || lower(cast(:query as varchar)) || '%'
                   or lower(n.recipient) like '%' || lower(cast(:query as varchar)) || '%'
                   or lower(n.content) like '%' || lower(cast(:query as varchar)) || '%'
                   or lower(n.event_id) like '%' || lower(cast(:query as varchar)) || '%')
            """,
            nativeQuery = true)
    Page<NotificationLog> search(
            @Param("query") String query,
            @Param("status") NotificationStatus status,
            @Param("channel") NotificationChannel channel,
            Pageable pageable);
}
