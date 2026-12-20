package com.haven.haven_backend.pooling.service.impl;

import com.haven.haven_backend.common.enums.HostelStatus;
import com.haven.haven_backend.common.exceptions.ForbiddenOperationException;
import com.haven.haven_backend.common.exceptions.ResourceNotFoundException;
import com.haven.haven_backend.identity.entity.User;
import com.haven.haven_backend.pooling.cache.CacheService;
import com.haven.haven_backend.pooling.dto.request.HostelPatchRequest;
import com.haven.haven_backend.pooling.dto.request.HostelRequest;
import com.haven.haven_backend.pooling.dto.response.HostelResponse;
import com.haven.haven_backend.pooling.dto.response.PoolDetailsResponse;
import com.haven.haven_backend.pooling.dto.response.PoolResponse;
import com.haven.haven_backend.pooling.entity.HostelHub;
import com.haven.haven_backend.pooling.entity.Pool;
import com.haven.haven_backend.pooling.mapper.HostelMapper;
import com.haven.haven_backend.pooling.repository.HostelRepository;
import com.haven.haven_backend.pooling.repository.PoolRepository;
import com.haven.haven_backend.pooling.service.HostelService;
import com.haven.haven_backend.pooling.strategy.PoolStrategyFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class HostelServiceImpl implements HostelService {
    private final HostelRepository hostelRepository;
    private final PoolRepository poolRepository;
    private final HostelMapper hostelMapper;
    private final PoolStrategyFactory poolStrategyFactory;
    private final CacheService cacheService;
    private static final Duration HOSTEL_BOARD_CACHE_TTL =
            Duration.ofMinutes(5);

    @Override
    public HostelResponse createHostel(HostelRequest request) {
        User u = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        UUID ownerId = u.getExternalId();

        String qrSlugKey = generateQrSlugKey(request.hostelName(), request.cityLocation());

        HostelHub h = HostelHub.builder()
                .hostelName(request.hostelName())
                .cityLocation(request.cityLocation())
                .qrSlugKey(qrSlugKey)
                .status(HostelStatus.ACTIVE)
                .ownerId(ownerId)
                .build();

        hostelRepository.save(h);
        log.info("Hostel created: hostelId={}, qrSlugKey={}", h.getExternalId(), h.getQrSlugKey());
        return hostelMapper.toHostelResponse(h);
    }

    @Override
    public HostelResponse getHostelByExternalId(UUID externalId) {
        HostelHub hostel = hostelRepository.findByExternalId(externalId)
                .orElseThrow(() -> new ResourceNotFoundException("HOSTEL", "Hostel with id " + externalId + " not found"));
        return hostelMapper.toHostelResponse(hostel);
    }

    @Override
    public HostelResponse updateHostel(UUID externalId, HostelPatchRequest request) {
        HostelHub hostel = hostelRepository.findByExternalId(externalId)
                .orElseThrow(() -> new ResourceNotFoundException("HOSTEL", "Hostel with id " + externalId + " not found"));

        var auth = SecurityContextHolder.getContext().getAuthentication();
        if(auth == null || !(auth.getPrincipal() instanceof User user)
                || !Objects.equals(hostel.getOwnerId(), user.getExternalId())) {
            throw new ForbiddenOperationException("Only the hostel owner can update the hostel.");
        }

        if(request.hostelName() != null) {
            hostel.setHostelName(request.hostelName());
        }
        if(request.cityLocation() != null) {
            hostel.setCityLocation(request.cityLocation());
        }
        String newQrSlugKey = generateQrSlugKey(hostel.getHostelName(), hostel.getCityLocation());
        cacheService.evict(boardCacheKey(hostel.getQrSlugKey()));
        hostel.setQrSlugKey(newQrSlugKey);

        hostelRepository.save(hostel);
        log.info("Hostel updated: hostelId={}, qrSlugKey={}", hostel.getExternalId(), hostel.getQrSlugKey());
        return hostelMapper.toHostelResponse(hostel);
    }

    @Override
    public List<HostelResponse> getAllHostels() {
        List<HostelHub> hostels = hostelRepository.findAll();

        return hostelMapper.toHostelResponseList(hostels);
    }

    @Override
    public HostelResponse getHostelByQrSlugKey(String qrSlugKey) {
        Optional<HostelResponse> cachedResponse = cacheService.get(boardCacheKey(qrSlugKey), HostelResponse.class);
        if (cachedResponse.isPresent()) {
            log.debug("Hostel board cache HIT: {}", qrSlugKey);
            return cachedResponse.get();
        }
        log.debug("Hostel board cache MISS: {}", qrSlugKey);
        HostelHub hostel = hostelRepository.findByQrSlugKey(qrSlugKey)
                .orElseThrow(() -> new ResourceNotFoundException("HOSTEL", "Hostel with qrSlugKey " + qrSlugKey + " not found"));
        HostelResponse response = hostelMapper.toHostelResponse(hostel);
        cacheService.put(boardCacheKey(qrSlugKey), response, HOSTEL_BOARD_CACHE_TTL);
        return response;
    }

    @Override
    public List<PoolResponse> getPoolsForHostel(UUID externalId) {
        HostelHub hostel = hostelRepository.findByExternalId(externalId)
                .orElseThrow(() -> new ResourceNotFoundException("HOSTEL", "Hostel with id " + externalId + " not found"));

        List<Pool> pools = poolRepository.findByHostelHubId(hostel.getId());
        return pools.stream().map(pool -> {

            PoolDetailsResponse details = poolStrategyFactory
                    .getStrategy(pool.getType())
                    .getDetailsResponse(pool);

            return new PoolResponse(
                    pool.getExternalId(),
                    pool.getType(),
                    pool.getOwnerId(),
                    pool.getHostelHub() != null
                            ? pool.getHostelHub().getExternalId()
                            : null,
                    pool.getCapacity(),
                    pool.getFilledSeats(),
                    pool.getCapacity() - pool.getFilledSeats(),
                    pool.getStatus(),
                    details,
                    pool.getCreatedAt(),
                    pool.getUpdatedAt()
            );
        }).toList();
    }

    private String boardCacheKey(String qrSlugKey) {
        return "hostel-board:" + qrSlugKey;
    }

    // Additional methods for hostel management can be added here
    private String generateQrSlugKey(String hostelName, String cityLocation) {
        String hostelSlug = slugify(hostelName);
        String citySlug = slugify(cityLocation);

        String suffix = UUID.randomUUID()
                .toString()
                .substring(0, 4);

        return hostelSlug + "-" + citySlug + "-" + suffix;
    }

    private String slugify(String value) {
        return value
                .toLowerCase()
                .trim()
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
    }
}
