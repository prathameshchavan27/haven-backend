package com.haven.haven_backend.pooling.service;

import java.util.UUID;

public interface PoolMemberService {
    String approvePoolMember(UUID poolMemberExternalId);

    String cancelPoolMember(UUID poolMemberExternalId);

    String rejectPoolMember(UUID poolMemberExternalId);
}
