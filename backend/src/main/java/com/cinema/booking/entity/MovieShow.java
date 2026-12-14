package com.cinema.booking.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/** One screening of a movie in a theatre at a given time. (Named MovieShow because SHOW is a keyword in some databases.) */
@Entity
@Table(name = "movie_shows")
@Getter @Setter @NoArgsConstructor
public class MovieShow {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "movie_id")
    private Movie movie;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "theatre_id")
    private Theatre theatre;

    @Column(nullable = false)
    private Instant startTime;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;
}
