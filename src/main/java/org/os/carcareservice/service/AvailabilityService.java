package org.os.carcareservice.service;

import org.os.carcareservice.dto.AvailabilityRequest;
import org.os.carcareservice.dto.AvailabilityResponse;
import java.util.List;

public interface AvailabilityService {
    List<AvailabilityResponse> getProviderAvailability(Long providerId);

    /**
     * Replaces a provider's entire weekly availability with the submitted slots.
     *
     * <p>The submission is validated as a whole before anything is persisted:
     * each slot's {@code startTime} must be strictly before its {@code endTime},
     * and within the same {@code dayOfWeek} no two slots may be exact duplicates
     * or overlap. When validation fails a
     * {@link org.os.carcareservice.exception.BadRequestException} is thrown and
     * the existing schedule is left untouched.
     *
     * @return the persisted availability after a successful replacement
     */
    List<AvailabilityResponse> updateProviderAvailability(String email, List<AvailabilityRequest> availabilityRequests);
    void deleteProviderAvailability(Long id);
    void deleteProviderAvailability(String email);
}