package org.os.carcareservice.service;

import lombok.RequiredArgsConstructor;
import org.os.carcareservice.dto.AvailabilityRequest;
import org.os.carcareservice.dto.AvailabilityResponse;
import org.os.carcareservice.entity.Availability;
import org.os.carcareservice.entity.Provider;
import org.os.carcareservice.exception.BadRequestException;
import org.os.carcareservice.repository.AvailabilityRepository;
import org.os.carcareservice.repository.ProviderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AvailabilityServiceImpl implements AvailabilityService {

    private final AvailabilityRepository availabilityRepository;
    private final ProviderRepository providerRepository;

    @Override
    public List<AvailabilityResponse> getProviderAvailability(Long providerId) {

        Provider provider = providerRepository.findById(providerId)
                .orElseThrow(() -> new RuntimeException("Provider not found with id: " + providerId));

        List<Availability> availabilityList = availabilityRepository.findByProvider(provider);
        return availabilityList.stream()
                .map(this::mapToAvailabilityResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public List<AvailabilityResponse> updateProviderAvailability(String email, List<AvailabilityRequest> availabilityRequests) {

        Provider provider = providerRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Provider not found with email: " + email));

        validateAvailabilityRequests(availabilityRequests);

        availabilityRepository.deleteByProviderEmail(email);

        List<Availability> newAvailability = availabilityRequests.stream()
                .map(request -> {
                    Availability availability = new Availability();
                    availability.setProvider(provider);
                    availability.setDayOfWeek(request.getDayOfWeek());
                    availability.setStartTime(request.getStartTime());
                    availability.setEndTime(request.getEndTime());
                    availability.setIsAvailable(request.getIsAvailable());
                    return availability;
                })
                .collect(Collectors.toList());

        List<Availability> savedAvailability = availabilityRepository.saveAll(newAvailability);

        return savedAvailability.stream()
                .map(this::mapToAvailabilityResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void deleteProviderAvailability(Long providerId) {
        availabilityRepository.deleteByProviderId(providerId);
    }

    /**
     * Validates the whole submission before any persistence happens.
     * Enforces startTime &lt; endTime per slot and, within each day, rejects
     * exact-duplicate and overlapping slots with distinct messages.
     */
    private void validateAvailabilityRequests(List<AvailabilityRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            return; // an empty submission simply clears the schedule
        }

        // Rule 1: each slot must start strictly before it ends.
        for (AvailabilityRequest request : requests) {
            if (request.getStartTime() == null || request.getEndTime() == null) {
                continue; // null values are reported by @NotNull at the web layer
            }
            if (!request.getStartTime().isBefore(request.getEndTime())) {
                throw new BadRequestException(
                        "Start time must be before end time for "
                                + formatSlot(request.getDayOfWeek(), request.getStartTime(), request.getEndTime()));
            }
        }

        // Rules 2 & 3: per day, reject exact duplicates and overlapping slots.
        Map<DayOfWeek, List<AvailabilityRequest>> slotsByDay = requests.stream()
                .collect(Collectors.groupingBy(AvailabilityRequest::getDayOfWeek));

        for (Map.Entry<DayOfWeek, List<AvailabilityRequest>> entry : slotsByDay.entrySet()) {
            DayOfWeek day = entry.getKey();
            List<AvailabilityRequest> daySlots = new ArrayList<>(entry.getValue());
            daySlots.sort(Comparator.comparing(AvailabilityRequest::getStartTime)
                    .thenComparing(AvailabilityRequest::getEndTime));

            AvailabilityRequest previous = null;
            AvailabilityRequest widestEndSlot = null; // earliest-seen slot with the largest endTime
            for (AvailabilityRequest current : daySlots) {
                if (previous != null
                        && previous.getStartTime().equals(current.getStartTime())
                        && previous.getEndTime().equals(current.getEndTime())) {
                    throw new BadRequestException(
                            "Duplicate time slot for "
                                    + formatSlot(day, current.getStartTime(), current.getEndTime()));
                }
                if (widestEndSlot != null && current.getStartTime().isBefore(widestEndSlot.getEndTime())) {
                    throw new BadRequestException(
                            "Overlapping time slots for " + day + ": "
                                    + formatRange(widestEndSlot.getStartTime(), widestEndSlot.getEndTime())
                                    + " overlaps " + formatRange(current.getStartTime(), current.getEndTime()));
                }
                if (widestEndSlot == null || current.getEndTime().isAfter(widestEndSlot.getEndTime())) {
                    widestEndSlot = current;
                }
                previous = current;
            }
        }
    }

    private String formatSlot(DayOfWeek day, LocalTime start, LocalTime end) {
        return day + " " + formatRange(start, end);
    }

    private String formatRange(LocalTime start, LocalTime end) {
        return start + "-" + end;
    }

    private AvailabilityResponse mapToAvailabilityResponse(Availability availability) {
        AvailabilityResponse response = new AvailabilityResponse();
        response.setId(availability.getId());
        response.setDayOfWeek(availability.getDayOfWeek());
        response.setStartTime(availability.getStartTime());
        response.setEndTime(availability.getEndTime());
        response.setIsAvailable(availability.getIsAvailable());
        return response;
    }

    @Override
    @Transactional
    public void deleteProviderAvailability(String email) {
        availabilityRepository.deleteByProviderEmail(email);
    }
}