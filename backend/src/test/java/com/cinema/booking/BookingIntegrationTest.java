package com.cinema.booking;

import com.cinema.booking.dto.BookingRequest;
import com.cinema.booking.dto.ShowRequest;
import com.cinema.booking.entity.*;
import com.cinema.booking.exception.SeatUnavailableException;
import com.cinema.booking.repository.*;
import com.cinema.booking.service.BookingService;
import com.cinema.booking.service.ShowService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Runs the real app (Spring context, security, JPA, Flyway migrations) against in-memory H2.
 * Hibernate "validate" makes startup fail if an entity does not match the migrated schema.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class BookingIntegrationTest {

    @Value("${local.server.port}") int port;
    @Autowired UserRepository userRepository;
    @Autowired MovieRepository movieRepository;
    @Autowired TheatreRepository theatreRepository;
    @Autowired ShowSeatRepository seatRepository;
    @Autowired BookingRepository bookingRepository;
    @Autowired ShowService showService;
    @Autowired BookingService bookingService;

    private final HttpClient http = HttpClient.newHttpClient();

    private HttpResponse<String> call(String method, String path, String token, String body) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json");
        if (token != null) b.header("Authorization", "Bearer " + token);
        b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String find(String json, String regex) {
        Matcher m = Pattern.compile(regex).matcher(json);
        assertTrue(m.find(), "Pattern " + regex + " not found in: " + json);
        return m.group(1);
    }

    private List<Long> findAllIds(String json) {
        Matcher m = Pattern.compile("\"id\":(\\d+)").matcher(json);
        List<Long> ids = new ArrayList<>();
        while (m.find()) ids.add(Long.parseLong(m.group(1)));
        return ids;
    }

    private String login(String email, String password) throws Exception {
        HttpResponse<String> r = call("POST", "/api/v1/auth/login", null,
                "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
        assertEquals(200, r.statusCode(), r.body());
        return find(r.body(), "\"accessToken\":\"([^\"]+)\"");
    }

    private String registerCustomer() throws Exception {
        String email = "viewer-" + UUID.randomUUID() + "@test.com";
        HttpResponse<String> r = call("POST", "/api/v1/auth/register", null,
                "{\"name\":\"Viewer\",\"email\":\"" + email + "\",\"password\":\"Password@123\"}");
        assertEquals(201, r.statusCode(), r.body());
        return find(r.body(), "\"accessToken\":\"([^\"]+)\"");
    }

    /** Creates a movie, a 2x5 theatre and a show directly through the services; returns the show id. */
    private Long newShow() {
        Movie m = new Movie();
        m.setTitle("Test Movie " + UUID.randomUUID());
        m.setDurationMinutes(120);
        m.setLanguage("English");
        m.setGenre("Drama");
        m = movieRepository.save(m);
        Theatre t = new Theatre();
        t.setName("Test Theatre");
        t.setCity("Pune");
        t.setSeatRows(2);
        t.setSeatsPerRow(5);
        t = theatreRepository.save(t);
        return showService.create(new ShowRequest(m.getId(), t.getId(),
                Instant.now().plus(2, ChronoUnit.DAYS), new BigDecimal("150.00"))).id();
    }

    private Long newUser() {
        User u = new User();
        u.setName("Racer");
        u.setEmail("racer-" + UUID.randomUUID() + "@test.com");
        u.setPassword("x");
        u.setRole(Role.CUSTOMER);
        return userRepository.save(u).getId();
    }

    @Test
    void browsingIsPublicButBookingsNeedLogin() throws Exception {
        assertEquals(200, call("GET", "/api/v1/movies", null, null).statusCode());
        assertEquals(200, call("GET", "/api/v1/shows", null, null).statusCode());
        assertEquals(200, call("GET", "/api/v1/theatres", null, null).statusCode());
        assertEquals(401, call("GET", "/api/v1/bookings", null, null).statusCode());
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        HttpResponse<String> r = call("POST", "/api/v1/auth/login", null,
                "{\"email\":\"admin@test.com\",\"password\":\"wrong-password\"}");
        assertEquals(401, r.statusCode());
    }

    @Test
    void customerCannotManageTheCatalogue() throws Exception {
        String token = registerCustomer();
        assertEquals(403, call("POST", "/api/v1/movies", token, "{}").statusCode());
        assertEquals(403, call("POST", "/api/v1/shows", token, "{}").statusCode());
        assertEquals(403, call("GET", "/api/v1/admin/bookings", token, null).statusCode());
    }

    @Test
    void invalidMovieReturnsValidationErrors() throws Exception {
        String admin = login("admin@test.com", "Admin@12345");
        HttpResponse<String> r = call("POST", "/api/v1/movies", admin, "{\"title\":\"\",\"durationMinutes\":0}");
        assertEquals(400, r.statusCode());
        assertTrue(r.body().contains("errors"));
    }

    @Test
    void fullBookingFlowThroughTheApi() throws Exception {
        String admin = login("admin@test.com", "Admin@12345");

        HttpResponse<String> theatre = call("POST", "/api/v1/theatres", admin,
                "{\"name\":\"Api Theatre\",\"city\":\"Nashik\",\"seatRows\":2,\"seatsPerRow\":5}");
        assertEquals(201, theatre.statusCode(), theatre.body());
        String theatreId = find(theatre.body(), "\"id\":(\\d+)");

        HttpResponse<String> movie = call("POST", "/api/v1/movies", admin,
                "{\"title\":\"Api Movie\",\"description\":\"d\",\"durationMinutes\":100,\"language\":\"English\",\"genre\":\"Action\"}");
        assertEquals(201, movie.statusCode(), movie.body());
        String movieId = find(movie.body(), "\"id\":(\\d+)");

        HttpResponse<String> show = call("POST", "/api/v1/shows", admin,
                "{\"movieId\":" + movieId + ",\"theatreId\":" + theatreId + ",\"startTime\":\""
                        + Instant.now().plus(2, ChronoUnit.DAYS) + "\",\"price\":200.00}");
        assertEquals(201, show.statusCode(), show.body());
        String showId = find(show.body(), "\"id\":(\\d+)");
        assertTrue(show.body().contains("\"seatsLeft\":10"));

        List<Long> seatIds = findAllIds(call("GET", "/api/v1/shows/" + showId + "/seats", null, null).body());
        assertEquals(10, seatIds.size());
        String body = "{\"showId\":" + showId + ",\"seatIds\":[" + seatIds.get(0) + "," + seatIds.get(1) + "]}";

        String alice = registerCustomer();
        HttpResponse<String> booked = call("POST", "/api/v1/bookings", alice, body);
        assertEquals(201, booked.statusCode(), booked.body());
        assertTrue(booked.body().contains("PENDING_PAYMENT"));
        String bookingId = find(booked.body(), "\"id\":(\\d+)");

        // somebody else cannot take the same seats
        String bob = registerCustomer();
        assertEquals(409, call("POST", "/api/v1/bookings", bob, body).statusCode());

        String payBody = "{\"method\":\"CARD\",\"idempotencyKey\":\"" + UUID.randomUUID() + "\"}";
        HttpResponse<String> paid = call("POST", "/api/v1/bookings/" + bookingId + "/pay", alice, payBody);
        assertEquals(200, paid.statusCode(), paid.body());
        assertTrue(paid.body().contains("SUCCESS"));

        // same idempotency key again: same payment, no second charge
        HttpResponse<String> retry = call("POST", "/api/v1/bookings/" + bookingId + "/pay", alice, payBody);
        assertEquals(find(paid.body(), "\"paymentId\":(\\d+)"), find(retry.body(), "\"paymentId\":(\\d+)"));

        assertTrue(call("GET", "/api/v1/shows/" + showId + "/seats", null, null).body().contains("BOOKED"));
        assertTrue(call("GET", "/api/v1/bookings/" + bookingId, alice, null).body().contains("CONFIRMED"));

        // cancelling a paid booking before the show refunds it and puts the seats back on sale
        HttpResponse<String> cancelled = call("POST", "/api/v1/bookings/" + bookingId + "/cancel", alice, null);
        assertEquals(200, cancelled.statusCode(), cancelled.body());
        assertTrue(cancelled.body().contains("CANCELLED"));
        String seatsAfter = call("GET", "/api/v1/shows/" + showId + "/seats", null, null).body();
        assertFalse(seatsAfter.contains("BOOKED") || seatsAfter.contains("HELD"));
        // and now the freed seats can be booked by someone else
        assertEquals(201, call("POST", "/api/v1/bookings", bob, body).statusCode());
    }

    /** The key guarantee: many people click the same seat at once, exactly one gets it. */
    @Test
    void concurrentBookingsOfTheSameSeatNeverDoubleBook() throws Exception {
        Long showId = newShow();
        List<ShowSeat> seats = seatRepository.findByShowIdOrderByRowLabelAscSeatNumberAsc(showId);
        Long seatA = seats.get(0).getId();
        Long seatB = seats.get(1).getId();

        int people = 16;
        List<Long> userIds = new ArrayList<>();
        for (int i = 0; i < people; i++) userIds.add(newUser());

        ExecutorService pool = Executors.newFixedThreadPool(people);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int i = 0; i < people; i++) {
            Long uid = userIds.get(i);
            // half of the people list the seats in the opposite order: sorted claiming must prevent deadlocks
            List<Long> wanted = (i % 2 == 0) ? List.of(seatA, seatB) : List.of(seatB, seatA);
            results.add(pool.submit(() -> {
                start.await();
                try {
                    bookingService.create(uid, new BookingRequest(showId, wanted));
                    return true;
                } catch (SeatUnavailableException e) {
                    return false;
                }
            }));
        }
        start.countDown();
        int successes = 0;
        for (Future<Boolean> f : results) {
            if (f.get(60, TimeUnit.SECONDS)) successes++;
        }
        pool.shutdown();

        assertEquals(1, successes, "exactly one person must get the seats");
        assertEquals(SeatStatus.HELD, seatRepository.findById(seatA).orElseThrow().getStatus());
        assertEquals(SeatStatus.HELD, seatRepository.findById(seatB).orElseThrow().getStatus());
    }

    @Test
    void expiredHoldIsReleasedSoOthersCanBook() {
        Long showId = newShow();
        Long seatId = seatRepository.findByShowIdOrderByRowLabelAscSeatNumberAsc(showId).get(0).getId();
        Long first = newUser();
        Long second = newUser();

        var booking = bookingService.create(first, new BookingRequest(showId, List.of(seatId)));
        assertThrows(SeatUnavailableException.class,
                () -> bookingService.create(second, new BookingRequest(showId, List.of(seatId))));

        // pretend the 5-minute hold ran out
        Booking b = bookingRepository.findById(booking.id()).orElseThrow();
        b.setHoldExpiresAt(Instant.now().minusSeconds(5));
        bookingRepository.save(b);

        assertTrue(bookingService.expireIfUnpaid(booking.id()));
        assertEquals(BookingStatus.EXPIRED, bookingRepository.findById(booking.id()).orElseThrow().getStatus());
        assertEquals(SeatStatus.AVAILABLE, seatRepository.findById(seatId).orElseThrow().getStatus());
        assertNotNull(bookingService.create(second, new BookingRequest(showId, List.of(seatId))));
    }

    // ---------------------------------------------------------------- auth tokens and catalogue admin

    private static final String MOVIE_JSON = "{\"title\":\"%s\",\"description\":\"A test film\",\"durationMinutes\":100,"
            + "\"language\":\"English\",\"genre\":\"Drama\"}";

    @Test
    void duplicateEmailRegistrationIsRejected() throws Exception {
        String email = "dup-" + UUID.randomUUID() + "@test.com";
        String body = "{\"name\":\"Dup\",\"email\":\"" + email + "\",\"password\":\"Password@123\"}";
        org.junit.jupiter.api.Assertions.assertEquals(201, call("POST", "/api/v1/auth/register", null, body).statusCode());
        org.junit.jupiter.api.Assertions.assertEquals(409, call("POST", "/api/v1/auth/register", null, body).statusCode());
    }

    @Test
    void refreshTokenWorksOnceAndThenStopsWorking() throws Exception {
        String email = "refresh-" + UUID.randomUUID() + "@test.com";
        HttpResponse<String> reg = call("POST", "/api/v1/auth/register", null,
                "{\"name\":\"Refresh\",\"email\":\"" + email + "\",\"password\":\"Password@123\"}");
        String refresh = find(reg.body(), "\"refreshToken\"\\s*:\\s*\"([^\"]+)\"");
        String body = "{\"refreshToken\":\"" + refresh + "\"}";

        org.junit.jupiter.api.Assertions.assertEquals(200, call("POST", "/api/v1/auth/refresh", null, body).statusCode());
        int reuse = call("POST", "/api/v1/auth/refresh", null, body).statusCode();
        org.junit.jupiter.api.Assertions.assertTrue(reuse >= 400 && reuse < 500, "used refresh token must be rejected, was " + reuse);
    }

    @Test
    void adminCanCreateUpdateAndDeleteAMovie() throws Exception {
        String admin = login("admin@test.com", "Admin@12345");

        HttpResponse<String> created = call("POST", "/api/v1/movies", admin, String.format(MOVIE_JSON, "IT Movie"));
        org.junit.jupiter.api.Assertions.assertEquals(201, created.statusCode(), created.body());
        String id = find(created.body(), "\"id\"\\s*:\\s*(\\d+)");

        HttpResponse<String> updated = call("PUT", "/api/v1/movies/" + id, admin, String.format(MOVIE_JSON, "IT Movie Renamed"));
        org.junit.jupiter.api.Assertions.assertEquals(200, updated.statusCode(), updated.body());
        org.junit.jupiter.api.Assertions.assertTrue(call("GET", "/api/v1/movies/" + id, null, null).body().contains("IT Movie Renamed"));

        int deleted = call("DELETE", "/api/v1/movies/" + id, admin, null).statusCode();
        org.junit.jupiter.api.Assertions.assertTrue(deleted == 200 || deleted == 204, "delete returned " + deleted);
        org.junit.jupiter.api.Assertions.assertEquals(404, call("GET", "/api/v1/movies/" + id, null, null).statusCode());
    }
}
