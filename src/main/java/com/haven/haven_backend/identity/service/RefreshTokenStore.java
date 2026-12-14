package com.haven.haven_backend.identity.service;

import java.time.Duration;
import java.util.UUID;

/**
 * Tracks which refresh tokens are still valid. A refresh token is accepted only while its id is stored here.
 */
public interface RefreshTokenStore {

    void save(String tokenId, UUID userExternalId, Duration ttl);

    /**
     * Atomically removes the token id. Returns true only for the single caller that removed it,
     * so a token can be exchanged at most once.
     */
    boolean consume(String tokenId);

    void revoke(String tokenId);
}
