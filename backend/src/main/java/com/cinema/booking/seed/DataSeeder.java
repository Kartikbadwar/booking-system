package com.cinema.booking.seed;

import com.cinema.booking.dto.ShowRequest;
import com.cinema.booking.entity.Movie;
import com.cinema.booking.entity.Role;
import com.cinema.booking.entity.Theatre;
import com.cinema.booking.entity.User;
import com.cinema.booking.repository.MovieRepository;
import com.cinema.booking.repository.TheatreRepository;
import com.cinema.booking.repository.UserRepository;
import com.cinema.booking.service.ShowService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** First start: creates the admin account, and (if enabled) demo movies, theatres and upcoming shows. */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final MovieRepository movieRepository;
    private final TheatreRepository theatreRepository;
    private final ShowService showService;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.email}") private String adminEmail;
    @Value("${app.admin.password}") private String adminPassword;
    @Value("${app.seed.demo-data:false}") private boolean demoData;

    private record DemoMovie(String title, String description, int minutes, String language, String genre) {}

    private static final List<DemoMovie> MOVIES = List.of(
        new DemoMovie("Midnight Heist", "A crew has one night to empty an unbreakable city vault.", 128, "English", "Thriller"),
        new DemoMovie("Monsoon Melodies", "Two street musicians fall in love during one long Mumbai monsoon.", 142, "Hindi", "Romance"),
        new DemoMovie("Galactic Run", "A rookie pilot races across the galaxy to deliver humanity's last message.", 135, "English", "Sci-Fi"),
        new DemoMovie("The Last Inning", "A retired captain coaches a village team through one final season.", 150, "Hindi", "Drama"),
        new DemoMovie("Laugh Factory", "A struggling comedy club has seven days to find its big break.", 118, "Hindi", "Comedy"),
        new DemoMovie("Haunted Hostel", "Four students discover why Room 13 has stayed empty for years.", 112, "Hindi", "Horror"),
        new DemoMovie("Rooftop Rebels", "A crew of parkour kids takes on the developer who wants to demolish their neighbourhood.", 138, "Hindi", "Action"),
        new DemoMovie("Silent Summit", "A mountain rescue team races a storm to reach climbers stranded near the peak.", 124, "English", "Adventure"));

    @Override
    public void run(String... args) {
        if (!userRepository.existsByEmail(adminEmail)) {
            User admin = new User();
            admin.setName("Administrator");
            admin.setEmail(adminEmail);
            admin.setPassword(passwordEncoder.encode(adminPassword));
            admin.setRole(Role.ADMIN);
            userRepository.save(admin);
            log.info("Created admin user {}", adminEmail);
        }
        if (demoData && movieRepository.count() == 0) {
            seedDemoData();
        }
    }

    private void seedDemoData() {
        List<Movie> movies = new ArrayList<>();
        for (DemoMovie d : MOVIES) {
            Movie m = new Movie();
            m.setTitle(d.title());
            m.setDescription(d.description());
            m.setDurationMinutes(d.minutes());
            m.setLanguage(d.language());
            m.setGenre(d.genre());
            m.setPosterUrl("/posters/" + d.title().toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "") + ".jpg");
            movies.add(movieRepository.save(m));
        }
        List<Theatre> theatres = new ArrayList<>();
        String[][] places = {{"CineMax Central", "Mumbai"}, {"Starplex", "Pune"}, {"Galaxy Screens", "Nashik"}};
        for (String[] p : places) {
            Theatre t = new Theatre();
            t.setName(p[0]);
            t.setCity(p[1]);
            t.setSeatRows(8);
            t.setSeatsPerRow(10);
            theatres.add(theatreRepository.save(t));
        }
        Instant base = Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
        int created = 0;
        for (int i = 0; i < movies.size(); i++) {
            for (int slot = 0; slot < 2; slot++) {
                Theatre theatre = theatres.get((i + slot) % theatres.size());
                Instant start = base.plus(i % 3, ChronoUnit.DAYS).plus(slot == 0 ? 0 : 4, ChronoUnit.HOURS);
                BigDecimal price = new BigDecimal(slot == 0 ? "180.00" : "250.00");
                showService.create(new ShowRequest(movies.get(i).getId(), theatre.getId(), start, price));
                created++;
            }
        }
        log.info("Seeded {} movies, {} theatres, {} shows (80 seats each)", movies.size(), theatres.size(), created);
    }
}
