package edu.sst.independentmakersmarketplace.service;

import edu.sst.independentmakersmarketplace.dto.SellerProfileCreateRequest;
import edu.sst.independentmakersmarketplace.dto.SellerProfilePatchRequest;
import edu.sst.independentmakersmarketplace.dto.SellerProfileReplaceRequest;
import edu.sst.independentmakersmarketplace.dto.SellerProfileResponse;
import edu.sst.independentmakersmarketplace.entity.SellerProfile;
import edu.sst.independentmakersmarketplace.repository.SellerProfileRepository;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SellerProfileService {

    private final SellerProfileRepository sellerProfileRepository;

    public SellerProfileService(SellerProfileRepository sellerProfileRepository) {
        this.sellerProfileRepository = sellerProfileRepository;
    }

    @Transactional
    public SellerProfileResponse create(SellerProfileCreateRequest request) {
        String shopName = requireNonBlank(request.getShopName(), "Shop name");
        String email = requireNonBlank(request.getEmail(), "Contact email");
        String description = requireNonBlank(request.getDescription(), "Shop description");
        Set<String> tags = normalizeTags(request.getTags());

        ensureEmailAvailable(email, null);

        SellerProfile profile = new SellerProfile(shopName, email, description, tags);
        SellerProfile saved = sellerProfileRepository.save(profile);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<SellerProfileResponse> findAll() {
        return sellerProfileRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public SellerProfileResponse findById(Long id) {
        return toResponse(getProfileOrThrow(id));
    }

    @Transactional
    public SellerProfileResponse replace(Long id, SellerProfileReplaceRequest request) {
        SellerProfile existing = getProfileOrThrow(id);

        String shopName = requireNonBlank(request.getShopName(), "Shop name");
        String email = requireNonBlank(request.getEmail(), "Contact email");
        String description = requireNonBlank(request.getDescription(), "Shop description");
        Set<String> tags = normalizeTags(request.getTags());

        ensureEmailAvailable(email, existing.getId());

        existing.setShopName(shopName);
        existing.setEmail(email);
        existing.setDescription(description);
        existing.setTags(tags);

        return toResponse(sellerProfileRepository.save(existing));
    }

    @Transactional
    public SellerProfileResponse patch(Long id, SellerProfilePatchRequest request) {
        SellerProfile existing = getProfileOrThrow(id);

        if (request.getShopName() != null) {
            existing.setShopName(requireNonBlank(request.getShopName(), "Shop name"));
        }
        if (request.getEmail() != null) {
            String email = requireNonBlank(request.getEmail(), "Contact email");
            ensureEmailAvailable(email, existing.getId());
            existing.setEmail(email);
        }
        if (request.getDescription() != null) {
            existing.setDescription(requireNonBlank(request.getDescription(), "Shop description"));
        }
        if (request.getTags() != null) {
            existing.setTags(normalizeTags(request.getTags()));
        }

        return toResponse(sellerProfileRepository.save(existing));
    }

    @Transactional(readOnly = true)
    public List<SellerProfileResponse> searchByTag(String tag) {
        String normalizedTag = requireNonBlank(tag, "Tag");
        return sellerProfileRepository.findDistinctByTag(normalizedTag).stream()
                .map(this::toResponse)
                .toList();
    }

    private SellerProfile getProfileOrThrow(Long id) {
        return sellerProfileRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Seller profile not found with id: " + id));
    }

    private void ensureEmailAvailable(String email, Long currentProfileId) {
        sellerProfileRepository.findByEmailIgnoreCase(email).ifPresent(found -> {
            if (currentProfileId == null || !found.getId().equals(currentProfileId)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "Contact email is already in use: " + email);
            }
        });
    }

    private String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, fieldName + " must not be blank");
        }
        return value.trim();
    }

    private Set<String> normalizeTags(List<String> rawTags) {
        if (rawTags == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Tags list is required");
        }
        Set<String> normalized = new LinkedHashSet<>();
        Set<String> seenLower = new LinkedHashSet<>();
        for (String tag : rawTags) {
            String trimmed = requireNonBlank(tag, "Tag");
            if (seenLower.add(trimmed.toLowerCase(Locale.ROOT))) {
                normalized.add(trimmed);
            }
        }
        return normalized;
    }

    private SellerProfileResponse toResponse(SellerProfile profile) {
        return new SellerProfileResponse(
                profile.getId(),
                profile.getShopName(),
                profile.getEmail(),
                profile.getDescription(),
                new ArrayList<>(profile.getTags())
        );
    }
}
