package org.os.carcareservice.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.os.carcareservice.dto.AvailabilityRequest;
import org.os.carcareservice.dto.AvailabilityResponse;
import org.os.carcareservice.entity.Provider;
import org.os.carcareservice.exception.BadRequestException;
import org.os.carcareservice.repository.AvailabilityRepository;
import org.os.carcareservice.repository.ProviderRepository;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AvailabilityServiceImplTest {

    private static final String EMAIL = "provider@example.com";

    @Mock
    private AvailabilityRepository availabilityRepository;

    @Mock
    private ProviderRepository providerRepository;

    @InjectMocks
    private AvailabilityServiceImpl service;

    @BeforeEach
    void setUp() {
        Provider provider = new Provider("Test Provider", EMAIL, "0100000000", "secret", "details");
        when(providerRepository.findByEmail(EMAIL)).thenReturn(Optional.of(provider));
    }

    private AvailabilityRequest slot(DayOfWeek day, String start, String end) {
        AvailabilityRequest request = new AvailabilityRequest();
        request.setDayOfWeek(day);
        request.setStartTime(LocalTime.parse(start));
        request.setEndTime(LocalTime.parse(end));
        return request;
    }

    private void stubSaveEcho() {
        when(availabilityRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void replacesScheduleForValidNonOverlappingSlots() {
        stubSaveEcho();
        List<AvailabilityRequest> requests = List.of(
                slot(DayOfWeek.MONDAY, "09:00", "12:00"),
                slot(DayOfWeek.MONDAY, "13:00", "17:00"),
                slot(DayOfWeek.TUESDAY, "10:00", "14:00"));

        List<AvailabilityResponse> result = service.updateProviderAvailability(EMAIL, requests);

        assertThat(result).hasSize(3);
        assertThat(result).extracting(AvailabilityResponse::getDayOfWeek)
                .containsExactly(DayOfWeek.MONDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY);
        verify(availabilityRepository).deleteByProviderEmail(EMAIL);
        verify(availabilityRepository).saveAll(anyList());
    }

    @Test
    void allowsBackToBackSlotsThatTouchButDoNotOverlap() {
        stubSaveEcho();
        List<AvailabilityRequest> requests = List.of(
                slot(DayOfWeek.MONDAY, "09:00", "12:00"),
                slot(DayOfWeek.MONDAY, "12:00", "15:00"));

        List<AvailabilityResponse> result = service.updateProviderAvailability(EMAIL, requests);

        assertThat(result).hasSize(2);
        verify(availabilityRepository).saveAll(anyList());
    }

    @Test
    void rejectsSlotWhereStartIsNotBeforeEnd() {
        List<AvailabilityRequest> requests = List.of(
                slot(DayOfWeek.MONDAY, "17:00", "09:00"));

        assertThatThrownBy(() -> service.updateProviderAvailability(EMAIL, requests))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Start time must be before end time");

        verifyNoScheduleMutation();
    }

    @Test
    void rejectsSlotWhereStartEqualsEnd() {
        List<AvailabilityRequest> requests = List.of(
                slot(DayOfWeek.MONDAY, "09:00", "09:00"));

        assertThatThrownBy(() -> service.updateProviderAvailability(EMAIL, requests))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Start time must be before end time");

        verifyNoScheduleMutation();
    }

    @Test
    void rejectsExactDuplicateSlotsOnSameDay() {
        List<AvailabilityRequest> requests = List.of(
                slot(DayOfWeek.MONDAY, "09:00", "12:00"),
                slot(DayOfWeek.MONDAY, "09:00", "12:00"));

        assertThatThrownBy(() -> service.updateProviderAvailability(EMAIL, requests))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Duplicate time slot")
                .hasMessageContaining("MONDAY");

        verifyNoScheduleMutation();
    }

    @Test
    void rejectsOverlappingSlotsOnSameDay() {
        List<AvailabilityRequest> requests = List.of(
                slot(DayOfWeek.MONDAY, "09:00", "12:00"),
                slot(DayOfWeek.MONDAY, "11:00", "13:00"));

        assertThatThrownBy(() -> service.updateProviderAvailability(EMAIL, requests))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Overlapping time slots")
                .hasMessageContaining("MONDAY");

        verifyNoScheduleMutation();
    }

    @Test
    void rejectsSlotFullyContainedInAnotherOnSameDay() {
        List<AvailabilityRequest> requests = List.of(
                slot(DayOfWeek.MONDAY, "09:00", "17:00"),
                slot(DayOfWeek.MONDAY, "10:00", "11:00"));

        assertThatThrownBy(() -> service.updateProviderAvailability(EMAIL, requests))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Overlapping time slots");

        verifyNoScheduleMutation();
    }

    @Test
    void allowsIdenticalTimesOnDifferentDays() {
        stubSaveEcho();
        List<AvailabilityRequest> requests = List.of(
                slot(DayOfWeek.MONDAY, "09:00", "12:00"),
                slot(DayOfWeek.TUESDAY, "09:00", "12:00"));

        List<AvailabilityResponse> result = service.updateProviderAvailability(EMAIL, requests);

        assertThat(result).hasSize(2);
        verify(availabilityRepository).saveAll(anyList());
    }

    private void verifyNoScheduleMutation() {
        verify(availabilityRepository, never()).deleteByProviderEmail(EMAIL);
        verify(availabilityRepository, never()).saveAll(anyList());
    }
}
