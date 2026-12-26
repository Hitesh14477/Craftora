package edu.sst.independentmakersmarketplace.service;

import edu.sst.independentmakersmarketplace.dto.ProductCreateRequest;
import edu.sst.independentmakersmarketplace.dto.ProductPatchRequest;
import edu.sst.independentmakersmarketplace.dto.ProductReplaceRequest;
import edu.sst.independentmakersmarketplace.dto.ProductResponse;
import edu.sst.independentmakersmarketplace.entity.Product;
import edu.sst.independentmakersmarketplace.entity.SellerProfile;
import edu.sst.independentmakersmarketplace.repository.ProductRepository;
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
public class ProductService {

    private final ProductRepository productRepository;
    private final SellerProfileRepository sellerProfileRepository;

    public ProductService(
            ProductRepository productRepository,
            SellerProfileRepository sellerProfileRepository) {
        this.productRepository = productRepository;
        this.sellerProfileRepository = sellerProfileRepository;
    }

    @Transactional
    public ProductResponse create(ProductCreateRequest request) {
        String name = requireNonBlank(request.getName(), "Product name");
        String description = requireNonBlank(request.getDescription(), "Product description");
        Set<String> tags = normalizeTags(request.getTags());
        SellerProfile owner = getOwnerOrThrow(request.getOwnerId());

        Product product = new Product(name, description, tags, owner);
        Product saved = productRepository.save(product);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> findAll() {
        return productRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse findById(Long id) {
        return toResponse(getProductOrThrow(id));
    }

    @Transactional
    public ProductResponse replace(Long id, ProductReplaceRequest request) {
        Product existing = getProductOrThrow(id);

        String name = requireNonBlank(request.getName(), "Product name");
        String description = requireNonBlank(request.getDescription(), "Product description");
        Set<String> tags = normalizeTags(request.getTags());
        SellerProfile owner = getOwnerOrThrow(request.getOwnerId());

        existing.setName(name);
        existing.setDescription(description);
        existing.setTags(tags);
        existing.setOwner(owner);

        return toResponse(productRepository.save(existing));
    }

    @Transactional
    public ProductResponse patch(Long id, ProductPatchRequest request) {
        Product existing = getProductOrThrow(id);

        if (request.getName() != null) {
            existing.setName(requireNonBlank(request.getName(), "Product name"));
        }
        if (request.getDescription() != null) {
            existing.setDescription(requireNonBlank(request.getDescription(), "Product description"));
        }
        if (request.getTags() != null) {
            existing.setTags(normalizeTags(request.getTags()));
        }
        if (request.getOwnerId() != null) {
            existing.setOwner(getOwnerOrThrow(request.getOwnerId()));
        }

        return toResponse(productRepository.save(existing));
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> searchByTag(String tag) {
        String normalizedTag = requireNonBlank(tag, "Tag");
        return productRepository.findDistinctByTag(normalizedTag).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> findByOwnerId(Long ownerId) {
        if (!sellerProfileRepository.existsById(ownerId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Seller profile not found with id: " + ownerId);
        }
        return productRepository.findByOwner_Id(ownerId).stream()
                .map(this::toResponse)
                .toList();
    }

    private Product getProductOrThrow(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Product not found with id: " + id));
    }

    private SellerProfile getOwnerOrThrow(Long ownerId) {
        return sellerProfileRepository.findById(ownerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Seller profile not found with id: " + ownerId));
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

    private ProductResponse toResponse(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                new ArrayList<>(product.getTags()),
                product.getOwner().getId()
        );
    }
}
