package com.cinema.booking.repository;

import com.cinema.booking.entity.Movie;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MovieRepository extends JpaRepository<Movie, Long> {

    long countByActiveTrue();

    @Query("""
            select m from Movie m
            where m.active = true
              and (:q = '' or lower(m.title) like lower(concat('%', :q, '%')))
            """)
    Page<Movie> search(@Param("q") String q, Pageable pageable);
}
