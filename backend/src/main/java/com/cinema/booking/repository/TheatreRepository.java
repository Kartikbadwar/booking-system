package com.cinema.booking.repository;

import com.cinema.booking.entity.Theatre;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TheatreRepository extends JpaRepository<Theatre, Long> {

    @Query("select t from Theatre t where (:city = '' or lower(t.city) = lower(:city)) order by t.city, t.name")
    List<Theatre> findByCity(@Param("city") String city);
}
