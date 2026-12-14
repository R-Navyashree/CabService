package com.lnt.ridedesk.admin;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DriverHistoryService {

    private final SavedDriverRepository driverRepository;
    private final DriverHistoryRepository historyRepository;

    public DriverHistoryService(SavedDriverRepository driverRepository,
                                DriverHistoryRepository historyRepository) {
        this.driverRepository = driverRepository;
        this.historyRepository = historyRepository;
    }

    public DriverHistory get(String phone) {
        requireDriver(phone);
        return historyRepository.find(phone);
    }

    @Transactional
    public DriverHistory saveNote(String phone, String rawNote) {
        requireDriver(phone);
        String note = rawNote == null ? "" : rawNote.trim();
        if (note.length() > 500) {
            throw new IllegalArgumentException("Driver note must be 500 characters or fewer.");
        }
        historyRepository.saveNote(phone, note.isEmpty() ? null : note);
        return historyRepository.find(phone);
    }

    private void requireDriver(String phone) {
        if (phone == null || driverRepository.findByPhone(phone).isEmpty()) {
            throw new IllegalArgumentException("Saved driver not found.");
        }
    }
}
