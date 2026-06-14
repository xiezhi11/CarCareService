package org.os.carcareservice.specification;

import org.os.carcareservice.entity.Request;
import org.os.carcareservice.entity.RequestStatus;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;

public class RequestSpecification {

    // --- Optional filters: a null value means "do not filter on this field" ---

    public static Specification<Request> hasStatus(String status) {
        return (root, query, cb) -> {
            if (status == null || status.isBlank()) {
                return null;
            }
            RequestStatus requestStatus;
            try {
                requestStatus = RequestStatus.valueOf(status.toUpperCase());
            } catch (IllegalArgumentException e) {
                return cb.disjunction();
            }
            return cb.equal(root.get("status"), requestStatus);
        };
    }

    public static Specification<Request> hasService(Integer serviceId) {
        return (root, query, cb) ->
                serviceId == null ? null : cb.equal(root.get("service").get("serviceId"), serviceId);
    }

    public static Specification<Request> createdAfter(LocalDateTime from) {
        return (root, query, cb) ->
                from == null ? null : cb.greaterThanOrEqualTo(root.get("createdAt"), from);
    }

    public static Specification<Request> createdBefore(LocalDateTime to) {
        return (root, query, cb) ->
                to == null ? null : cb.lessThanOrEqualTo(root.get("createdAt"), to);
    }

    // --- Mandatory ownership scopes: always applied so a caller can never widen
    //     beyond their own requests. A null id yields "= null", which matches nothing. ---

    public static Specification<Request> belongsToCustomer(Long customerId) {
        return (root, query, cb) -> cb.equal(root.get("customer").get("id"), customerId);
    }

    public static Specification<Request> handledByProvider(String email) {
        return (root, query, cb) -> cb.equal(root.get("provider").get("email"), email);
    }
}
