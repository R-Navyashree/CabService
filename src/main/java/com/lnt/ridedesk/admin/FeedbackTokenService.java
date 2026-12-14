package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class FeedbackTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String INVALID_LINK =
            "This feedback link is invalid, expired or already used.";

    private final AdminBookingRepository bookingRepository;
    private final FeedbackRepository feedbackRepository;

    public FeedbackTokenService(AdminBookingRepository bookingRepository,
                                FeedbackRepository feedbackRepository) {
        this.bookingRepository = bookingRepository;
        this.feedbackRepository = feedbackRepository;
    }

    @Transactional
    public FeedbackLink createLink(long bookingId, String publicBaseUrl) {
        Booking booking = bookingRepository.findByIdForUpdate(bookingId);
        if (booking == null) throw new IllegalArgumentException("Booking not found.");
        if (!"COMPLETED".equals(booking.getStatus())) {
            throw new IllegalArgumentException("Feedback links are available after trip completion.");
        }
        if (feedbackRepository.hasFeedback(bookingId)) {
            throw new IllegalArgumentException("Feedback has already been submitted for this trip.");
        }
        if (booking.getPhone() == null || booking.getPhone().isBlank()) {
            throw new IllegalArgumentException("Customer phone is unavailable for this booking.");
        }

        byte[] rawToken = new byte[32];
        RANDOM.nextBytes(rawToken);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(rawToken);
        String tokenHash = hash(token);
        LocalDateTime expiresAt = LocalDateTime.now().plusDays(7);
        feedbackRepository.insertToken(bookingId, tokenHash, expiresAt);

        String baseUrl = publicBaseUrl == null ? "" : publicBaseUrl.trim();
        while (baseUrl.endsWith("/")) baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        String url = baseUrl + "/feedback/" + token;
        String message = "Thank you for riding with us. Please share your feedback: " + url;
        return new FeedbackLink(url, booking.getPhone(), message);
    }

    public FeedbackPrompt prompt(String token) {
        FeedbackTokenRecord record = validRecord(token);
        Booking booking = bookingRepository.findById(record.bookingId());
        if (booking == null) throw invalidLink();
        return new FeedbackPrompt(booking.getReference());
    }

    @Transactional
    public BookingFeedback submit(String token, FeedbackRequest request) {
        if (request == null) throw new IllegalArgumentException("Feedback is required.");
        if (request.getRating() == null || request.getRating() < 1 || request.getRating() > 5) {
            throw new IllegalArgumentException("Rating must be from 1 to 5.");
        }
        String comment = request.getComment() == null ? "" : request.getComment().trim();
        if (comment.length() > 500) {
            throw new IllegalArgumentException("Feedback comment must be 500 characters or fewer.");
        }

        String tokenHash = hash(validateToken(token));
        FeedbackTokenRecord record = feedbackRepository.findTokenForUpdate(tokenHash);
        if (!isValid(record)) throw invalidLink();
        Booking booking = bookingRepository.findByIdForUpdate(record.bookingId());
        if (booking == null || !"COMPLETED".equals(booking.getStatus())) throw invalidLink();
        if (feedbackRepository.hasFeedback(record.bookingId())) {
            throw new IllegalArgumentException("Feedback has already been submitted for this trip.");
        }

        LocalDateTime now = LocalDateTime.now();
        feedbackRepository.insertFeedback(
                record.bookingId(), request.getRating(), comment.isEmpty() ? null : comment, now);
        if (feedbackRepository.markTokenUsed(tokenHash, now) != 1) throw invalidLink();
        return new BookingFeedback(record.bookingId(), request.getRating(),
                comment.isEmpty() ? null : comment, now);
    }

    public static String validateToken(String token) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) {
            throw invalidLink();
        }
        return token;
    }

    private FeedbackTokenRecord validRecord(String token) {
        String tokenHash = hash(validateToken(token));
        FeedbackTokenRecord record = feedbackRepository.findToken(tokenHash);
        if (!isValid(record)) throw invalidLink();
        return record;
    }

    private boolean isValid(FeedbackTokenRecord record) {
        return record != null && record.usedAt() == null
                && record.expiresAt() != null
                && record.expiresAt().isAfter(LocalDateTime.now());
    }

    private String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable.", e);
        }
    }

    private static IllegalArgumentException invalidLink() {
        return new IllegalArgumentException(INVALID_LINK);
    }
}
