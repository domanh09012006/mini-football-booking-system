package com.example.minifootballbookingsystem.booking.repository;

import com.example.minifootballbookingsystem.booking.entity.Booking;
import com.example.minifootballbookingsystem.booking.entity.BookingStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repository for {@link Booking} entities.
 */
public interface BookingRepository extends JpaRepository<Booking, Long> {

    Optional<Booking> findByCancelToken(String cancelToken);

    @Query("""
        SELECT b FROM Booking b
        JOIN FETCH b.venue v
        JOIN FETCH b.pitch p
        WHERE b.cancelToken = :cancelToken
        """)
    Optional<Booking> findByCancelTokenWithVenueAndPitch(@Param("cancelToken") String cancelToken);

    /**
     * Acquires a PostgreSQL {@code SELECT ... FOR UPDATE} lock on the booking row only
     * (without joining venue/pitch) so owner status updates and seen-marking cannot race
     * with public cancellation or contend with unrelated pitch/venue row locks.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Booking b WHERE b.id = :id")
    Optional<Booking> findByIdForUpdate(@Param("id") Long id);

    /**
     * Acquires a PostgreSQL {@code SELECT ... FOR UPDATE} lock on the booking row only
     * (without joining venue/pitch) so public cancellation cannot race with owner status updates
     * or contend with unrelated pitch/venue row locks.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Booking b WHERE b.cancelToken = :cancelToken")
    Optional<Booking> findByCancelTokenForUpdate(@Param("cancelToken") String cancelToken);

    /**
     * Returns bookings starting within {@code [dayStart, dayEnd)} so overnight bookings appear
     * strictly on their start date in the venue's timezone.
     */
    @Query("""
        SELECT b FROM Booking b
        JOIN FETCH b.pitch p
        WHERE b.venue.id = :venueId
          AND b.startAt >= :dayStart
          AND b.startAt < :dayEnd
        ORDER BY b.startAt ASC, b.id ASC
        """)
    List<Booking> findStartingInDay(
        @Param("venueId") Long venueId,
        @Param("dayStart") Instant dayStart,
        @Param("dayEnd") Instant dayEnd
    );

    @Query("""
        SELECT COUNT(b), MIN(b.createdAt)
        FROM Booking b
        WHERE b.venue.id = :venueId
          AND b.seenByOwner = false
          AND b.endAt > :now
        """)
    List<Object[]> aggregateUnseenActiveByVenueId(
        @Param("venueId") Long venueId,
        @Param("now") Instant now
    );

    @Query("""
        SELECT b FROM Booking b
        JOIN FETCH b.pitch p
        WHERE b.venue.id = :venueId
          AND b.startAt < :dayEnd
          AND b.endAt > :dayStart
        ORDER BY b.startAt ASC
        """)
    List<Booking> findOverlappingInDay(
        @Param("venueId") Long venueId,
        @Param("dayStart") Instant dayStart,
        @Param("dayEnd") Instant dayEnd
    );

    @Query("""
        SELECT b FROM Booking b
        JOIN FETCH b.pitch p
        WHERE p.id IN :pitchIds
          AND b.status <> com.example.minifootballbookingsystem.booking.entity.BookingStatus.CANCELLED
          AND b.startAt < :dayEnd
          AND b.endAt > :dayStart
        """)
    List<Booking> findNonCancelledOverlappingByPitchIds(
        @Param("pitchIds") Collection<Long> pitchIds,
        @Param("dayStart") Instant dayStart,
        @Param("dayEnd") Instant dayEnd
    );

    long countByPitchIdAndStatusAndStartAtAfter(Long pitchId, BookingStatus status, Instant now);

    long countByVenueIdAndPhoneAndStatusAndStartAtAfter(
        Long venueId,
        String phone,
        BookingStatus status,
        Instant now
    );

    @Query("""
        SELECT COUNT(b) > 0 FROM Booking b
        WHERE b.pitch.id = :pitchId
          AND b.status <> com.example.minifootballbookingsystem.booking.entity.BookingStatus.CANCELLED
          AND b.startAt < :endAt
          AND b.endAt > :startAt
        """)
    boolean existsNonCancelledOverlappingByPitchId(
        @Param("pitchId") Long pitchId,
        @Param("startAt") Instant startAt,
        @Param("endAt") Instant endAt
    );

    @Query("""
        SELECT b.pitch.id, COUNT(b)
        FROM Booking b
        WHERE b.venue.id = :venueId
          AND b.status = com.example.minifootballbookingsystem.booking.entity.BookingStatus.CONFIRMED
          AND b.startAt > :now
        GROUP BY b.pitch.id
        """)
    List<Object[]> countUpcomingConfirmedGroupedByPitch(
        @Param("venueId") Long venueId,
        @Param("now") Instant now
    );

    @Query("""
        SELECT b.pitch.id, COUNT(b)
        FROM Booking b
        WHERE b.pitch.id IN :pitchIds
          AND b.status = com.example.minifootballbookingsystem.booking.entity.BookingStatus.CONFIRMED
          AND b.startAt < :endAt
          AND b.endAt > :startAt
        GROUP BY b.pitch.id
        """)
    List<Object[]> countOverlappingConfirmedGroupedByPitch(
        @Param("pitchIds") Collection<Long> pitchIds,
        @Param("startAt") Instant startAt,
        @Param("endAt") Instant endAt
    );
}
