package org.os.carcareservice.service;

import org.os.carcareservice.dto.PageResponse;
import org.os.carcareservice.dto.RequestFilter;
import org.os.carcareservice.dto.RequestRequest;
import org.os.carcareservice.dto.RequestResponse;
import org.os.carcareservice.dto.StatusHistoryResponse;
import org.os.carcareservice.entity.RequestStatus;
import org.os.carcareservice.entity.RequestStatusChange;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface RequestService {
    RequestResponse createRequest(RequestRequest request);
    RequestResponse getRequestById(Integer requestId);
    PageResponse<RequestResponse> getCustomerRequests(Long customerId, RequestFilter filter, Pageable pageable);
    List<RequestResponse> getCustomerRequestsByToken(String token); // will implement later with auth
    List<StatusHistoryResponse> getRequestStatusHistory(Integer requestId);
    void cancelRequest(Integer requestId);
    PageResponse<RequestResponse> getAllRequests(RequestFilter filter, Pageable pageable);
    List<RequestResponse> getRequestsByStatus(String status);
    PageResponse<RequestResponse> getProviderRequests(String email, RequestFilter filter, Pageable pageable);
//    List<RequestResponse> getProviderRequestsByToken(String token);
    RequestResponse updateStatus(Integer requestId, RequestStatus status);
    List<StatusHistoryResponse> getProviderRequestsHistory(String email);
}
