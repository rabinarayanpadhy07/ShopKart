package com.example.demo.service;

import com.example.demo.entity.Category;
import com.example.demo.entity.Product;
import com.example.demo.entity.ProductImage;
import com.example.demo.repository.ProductRepository;
import com.example.demo.repository.ProductImageRepository;
import com.example.demo.repository.CategoryRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class ProductService {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductImageRepository productImageRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    public List<Product> getProductsByCategory(String categoryName) {
        if (categoryName != null && !categoryName.isEmpty()) {
            Optional<Category> categoryOpt = categoryRepository.findByCategoryName(categoryName);
            if (categoryOpt.isPresent()) {
                Category category = categoryOpt.get();
                return productRepository.findByCategory_CategoryId(category.getCategoryId());
            } else {
                throw new RuntimeException("Category not found");
            }
        } else {
            return productRepository.findAll();
        }
    }

    public Optional<Product> getProductById(Integer productId) {
        if (productId == null) {
            return Optional.empty();
        }
        return productRepository.findById(productId);
    }

    public Page<Product> getFilteredProducts(
            String search,
            String category,
            String brand,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Double minRating,
            Boolean inStock,
            Pageable pageable) {
        return productRepository.findFilteredProducts(
                search, category, brand, minPrice, maxPrice, minRating, inStock, pageable);
    }

    public List<Product> getSearchSuggestions(String query, int limit) {
        if (query == null || query.trim().length() < 1) {
            return List.of();
        }
        Pageable pageable = org.springframework.data.domain.PageRequest.of(0, Math.max(1, limit));
        return productRepository.findSearchSuggestions(query.trim(), pageable);
    }

    private volatile List<String> cachedBrands = null;
    private volatile long lastBrandCacheTime = 0;
    private volatile List<Category> cachedCategories = null;
    private volatile long lastCategoryCacheTime = 0;
    private static final long CACHE_TTL_MS = 300_000; // 5 minutes

    public void invalidateCatalogCaches() {
        cachedBrands = null;
        lastBrandCacheTime = 0;
        cachedCategories = null;
        lastCategoryCacheTime = 0;
    }

    public List<String> getDistinctBrands() {
        long now = System.currentTimeMillis();
        if (cachedBrands == null || (now - lastBrandCacheTime) > CACHE_TTL_MS) {
            synchronized (this) {
                if (cachedBrands == null || (now - lastBrandCacheTime) > CACHE_TTL_MS) {
                    cachedBrands = productRepository.findDistinctBrands();
                    lastBrandCacheTime = now;
                }
            }
        }
        return cachedBrands;
    }

    public java.util.Map<String, Object> getProductFilters() {
        return java.util.Map.of(
            "brands", getDistinctBrands(),
            "categories", getAllCategories()
        );
    }

    public List<String> getProductImages(Integer productId) {
        List<ProductImage> productImages = productImageRepository.findByProduct_ProductId(productId);
        List<String> imageUrls = new ArrayList<>();
        for (ProductImage image : productImages) {
            imageUrls.add(image.getImageUrl());
        }
        return imageUrls;
    }

    public java.util.Map<Integer, List<String>> getProductImagesForProducts(List<Integer> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return new java.util.HashMap<>();
        }
        // Ordered by insertion so the first image is always the primary/cover photo
        List<ProductImage> productImages = productImageRepository.findByProduct_ProductIdInOrderByImageIdAsc(productIds);
        java.util.Map<Integer, List<String>> imagesMap = new java.util.HashMap<>();
        for (ProductImage image : productImages) {
            imagesMap.computeIfAbsent(image.getProduct().getProductId(), k -> new ArrayList<>())
                     .add(image.getImageUrl());
        }
        return imagesMap;
    }

    public List<Product> getRelatedProducts(Product product, int limit) {
        if (product.getCategory() == null) {
            return List.of();
        }
        Pageable pageable = org.springframework.data.domain.PageRequest.of(0, Math.max(1, limit),
                org.springframework.data.domain.Sort.by("averageRating").descending());
        return productRepository.findByCategory_CategoryIdAndProductIdNot(
                product.getCategory().getCategoryId(), product.getProductId(), pageable);
    }

    public List<Category> getAllCategories() {
        long now = System.currentTimeMillis();
        if (cachedCategories == null || (now - lastCategoryCacheTime) > CACHE_TTL_MS) {
            synchronized (this) {
                if (cachedCategories == null || (now - lastCategoryCacheTime) > CACHE_TTL_MS) {
                    cachedCategories = categoryRepository.findAll();
                    lastCategoryCacheTime = now;
                }
            }
        }
        return cachedCategories;
    }
}