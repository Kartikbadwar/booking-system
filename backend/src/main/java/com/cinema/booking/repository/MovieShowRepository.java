package com.cinema.booking.repository;

import com.cinema.booking.entity.MovieShow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface MovieShowRepository extends JpaRepository<MovieShow, Long> {

    long countByStartTimeAfter(Instant time);

    @Query("""
            select s from MovieShow s join fetch s.movie join fetch s.theatre
            where s.startTime > :now
              and (:movieId is null or s.movie.id = :movieId)
              and (:city = '' or lower(s.theatre.city) = lower(:city))
            order by s.startTime
            """)
    List<MovieShow> findUpcoming(@Param("now") Instant now, @Param("movieId") Long movieId, @Param("city") String city);
}
