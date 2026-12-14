package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FeedbackTokenServiceTest {

    private final AdminBookingRepository bookingRepository = mock(AdminBookingRepository.class);
    private final FeedbackRepository feedbackRepository = mock(FeedbackRepository.class);
    private final FeedbackTokenService service =
            new FeedbackTokenService(bookingRepository, feedbackRepository);

    @Test
    void createsLongRandomLinkAndPersistsOnlyItsHash() throws Exception {
        Booking booking = completedBooking();
        when(bookingRepository.findByIdForUpdate(1L)).thenReturn(booking);
        when(feedbackRepository.hasFeedback(1L)).thenReturn(false);

        FeedbackLink link = service.createLink(1L, "https://example.test/");

        String token = link.url().substring(link.url().lastIndexOf('/') + 1);
        assertEquals(43, token.length());
        assertFalse(link.url().contains("9999999999"));
        assertEquals("9999999999", link.customerPhone());
        assertEquals("https://example.test/feedback/" + token, link.url());
        verify(feedbackRepository).insertToken(eq(1L), eq(hash(token)), any(LocalDateTime.class));
    }

    @Test
    void consumesValidTokenOnceAndStoresRatingAndComment() throws Exception {
        String token = "A".repeat(43);
        String hash = hash(token);
        when(feedbackRepository.findTokenForUpdate(hash))
                .thenReturn(new FeedbackTokenRecord(1L, LocalDateTime.now().plusDays(1), null));
        when(bookingRepository.findByIdForUpdate(1L)).thenReturn(completedBooking());
        when(feedbackRepository.hasFeedback(1L)).thenReturn(false);
        when(feedbackRepository.markTokenUsed(eq(hash), any(LocalDateTime.class))).thenReturn(1);
        FeedbackRequest request = new FeedbackRequest();
        request.setRating(5);
        request.setComment(" Very good ");

        BookingFeedback feedback = service.submit(token, request);

        assertEquals(5, feedback.rating());
        assertEquals("Very good", feedback.comment());
        verify(feedbackRepository).insertFeedback(eq(1L), eq(5), eq("Very good"),
                any(LocalDateTime.class));
        verify(feedbackRepository).markTokenUsed(eq(hash), any(LocalDateTime.class));
    }

    @Test
    void rejectsExpiredOrAlreadyUsedTokens() throws Exception {
        String token = "B".repeat(43);
        String hash = hash(token);
        when(feedbackRepository.findTokenForUpdate(hash))
                .thenReturn(new FeedbackTokenRecord(1L, LocalDateTime.now().minusSeconds(1), null));
        FeedbackRequest request = new FeedbackRequest();
        request.setRating(4);

        assertThrows(IllegalArgumentException.class, () -> service.submit(token, request));
        verify(feedbackRepository, never()).insertFeedback(
                eq(1L), eq(4), any(), any(LocalDateTime.class));
    }

    @Test
    void loadsFeedbackPromptWithoutTakingSubmissionLock() throws Exception {
        String token = "E".repeat(43);
        when(feedbackRepository.findToken(hash(token)))
                .thenReturn(new FeedbackTokenRecord(1L, LocalDateTime.now().plusDays(1), null));
        when(bookingRepository.findById(1L)).thenReturn(completedBooking());

        assertEquals("RD-1", service.prompt(token).bookingReference());
        verify(feedbackRepository, never()).findTokenForUpdate(any());
    }

    @Test
    void rejectsTokenReuseAfterItHasBeenConsumed() throws Exception {
        String token = "D".repeat(43);
        when(feedbackRepository.findTokenForUpdate(hash(token)))
                .thenReturn(new FeedbackTokenRecord(
                        1L, LocalDateTime.now().plusDays(1), LocalDateTime.now()));
        FeedbackRequest request = new FeedbackRequest();
        request.setRating(4);

        assertThrows(IllegalArgumentException.class, () -> service.submit(token, request));
        verify(feedbackRepository, never()).insertFeedback(
                eq(1L), eq(4), any(), any(LocalDateTime.class));
    }

    @Test
    void rejectsInvalidRatingBeforeTokenLookup() {
        FeedbackRequest request = new FeedbackRequest();
        request.setRating(6);

        assertThrows(IllegalArgumentException.class,
                () -> service.submit("C".repeat(43), request));
        verify(feedbackRepository, never()).findTokenForUpdate(any());
    }

    private Booking completedBooking() {
        Booking booking = new Booking();
        booking.setId(1L);
        booking.setStatus("COMPLETED");
        booking.setReference("RD-1");
        booking.setPhone("9999999999");
        return booking;
    }

    private String hash(String token) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8)));
    }
}
