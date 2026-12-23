package com.example.demo.service.admin;

import com.example.demo.entity.Category;
import com.example.demo.entity.Product;
import com.example.demo.entity.ProductImage;
import com.example.demo.repository.CategoryRepository;
import com.example.demo.repository.ProductImageRepository;
import com.example.demo.repository.ProductRepository;
import com.example.demo.service.ProductService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class AdminProductService {

    private final ProductRepository productRepository;
    private final ProductImageRepository productImageRepository;
    private final CategoryRepository categoryRepository;
    private final ProductService productService;

    public AdminProductService(ProductRepository productRepository,
                               ProductImageRepository productImageRepository,
                               CategoryRepository categoryRepository,
                               ProductService productService) {
        this.productRepository = productRepository;
        this.productImageRepository = productImageRepository;
        this.categoryRepository = categoryRepository;
        this.productService = productService;
    }

    public Product addProductWithImage(String name, String description, Double price, Integer stock, Integer categoryId, String imageUrl, String brand) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Product name cannot be empty");
        }
        if (price == null || !Double.isFinite(price) || price < 0) {
            throw new IllegalArgumentException("Product price must be a valid non-negative number");
        }
        if (stock == null || stock < 0) {
            throw new IllegalArgumentException("Product stock must be a non-negative integer");
        }
        if (categoryId == null) {
            throw new IllegalArgumentException("Category ID is required");
        }
        if (imageUrl == null || imageUrl.isBlank()) {
            throw new IllegalArgumentException("Product image URL cannot be empty");
        }
        Optional<Category> category = categoryRepository.findById(categoryId);
        if (category.isEmpty()) {
            throw new IllegalArgumentException("Invalid category ID");
        }

        Product product = new Product();
        product.setName(name.trim());
        product.setDescription(description);
        product.setBrand(brand != null && !brand.isBlank() ? brand.trim() : null);
        product.setPrice(BigDecimal.valueOf(price));
        product.setStock(stock);
        product.setCategory(category.get());
        product.setCreatedAt(LocalDateTime.now());
        product.setUpdatedAt(LocalDateTime.now());

        Product savedProduct = productRepository.save(product);

        ProductImage productImage = new ProductImage();
        productImage.setProduct(savedProduct);
        productImage.setImageUrl(imageUrl.trim());
        productImageRepository.save(productImage);

        productService.invalidateCatalogCaches();
        return savedProduct;
    }

    public void deleteProduct(Integer productId) {
        if (!productRepository.existsById(productId)) {
            throw new IllegalArgumentException("Product not found");
        }

        productImageRepository.deleteByProductId(productId);
        productRepository.deleteById(productId);
        productService.invalidateCatalogCaches();
    }

    public Product modifyProduct(Integer productId, String name, String description, Double price, Integer stock, Integer categoryId, String imageUrl, String brand) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found with ID: " + productId));

        if (categoryId != null) {
            Category category = categoryRepository.findById(categoryId)
                    .orElseThrow(() -> new IllegalArgumentException("Category not found with ID: " + categoryId));
            product.setCategory(category);
        }

        if (name != null) {
            if (name.isBlank()) {
                throw new IllegalArgumentException("Product name cannot be empty");
            }
            product.setName(name.trim());
        }
        if (description != null) product.setDescription(description);
        if (price != null) {
            if (!Double.isFinite(price) || price < 0) {
                throw new IllegalArgumentException("Product price must be a valid non-negative number");
            }
            product.setPrice(BigDecimal.valueOf(price));
        }
        if (stock != null) {
            if (stock < 0) {
                throw new IllegalArgumentException("Product stock must be a non-negative integer");
            }
            product.setStock(stock);
        }
        if (brand != null) product.setBrand(brand.isBlank() ? null : brand.trim());
        product.setUpdatedAt(LocalDateTime.now());

        Product savedProduct = productRepository.save(product);

        if (imageUrl != null && !imageUrl.isBlank()) {
            String trimmedUrl = imageUrl.trim();
            List<ProductImage> existing = productImageRepository.findByProduct_ProductIdInOrderByImageIdAsc(List.of(productId));
            ProductImage cover = existing.isEmpty() ? new ProductImage() : existing.get(0);
            if (!trimmedUrl.equals(cover.getImageUrl())) {
                cover.setProduct(savedProduct);
                cover.setImageUrl(trimmedUrl);
                productImageRepository.save(cover);
            }
        }

        productService.invalidateCatalogCaches();
        return savedProduct;
    }

    public Category addCategory(String categoryName) {
        if (categoryRepository.findByCategoryName(categoryName).isPresent()) {
            throw new IllegalArgumentException("Category already exists");
        }
        Category category = new Category();
        category.setCategoryName(categoryName);
        Category saved = categoryRepository.save(category);
        productService.invalidateCatalogCaches();
        return saved;
    }
}