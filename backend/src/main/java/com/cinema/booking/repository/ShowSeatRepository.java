package com.cinema.booking.repository;

import com.cinema.booking.entity.Booking;
import com.cinema.booking.entity.SeatStatus;
import com.cinema.booking.entity.ShowSeat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ShowSeatRepository extends JpaRepository<ShowSeat, Long> {

    List<ShowSeat> findByShowIdOrderByRowLabelAscSeatNumberAsc(Long showId);

    long countByShowIdAndStatus(Long showId, SeatStatus status);

    /**
     * The heart of the system: claim ONE seat atomically. The WHERE clause only matches while the seat is still
     * AVAILABLE, so when many people click the same seat at once the database lets exactly one UPDATE succeed.
     * Returns 1 if this booking got the seat, 0 if someone else already has it.
     */
    @Modifying
    @Query("""
            update ShowSeat s set s.status = com.cinema.booking.entity.SeatStatus.HELD, s.booking = :booking
            where s.id = :id and s.show.id = :showId and s.status = com.cinema.booking.entity.SeatStatus.AVAILABLE
            """)
    int claim(@Param("id") Long id, @Param("showId") Long showId, @Param("booking") Booking booking);

    /** Payment succeeded: held seats become booked. */
    @Modifying
    @Query("update ShowSeat s set s.status = com.cinema.booking.entity.SeatStatus.BOOKED where s.booking.id = :bookingId")
    int confirm(@Param("bookingId") Long bookingId);

    /** Cancelled or expired: seats go back on sale. */
    @Modifying
    @Query("update ShowSeat s set s.status = com.cinema.booking.entity.SeatStatus.AVAILABLE, s.booking = null where s.booking.id = :bookingId")
    int release(@Param("bookingId") Long bookingId);
}
