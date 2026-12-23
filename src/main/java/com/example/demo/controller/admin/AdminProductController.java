// Admin Controller for Add Product functionality
package com.example.demo.controller.admin;

import com.example.demo.entity.Product;
import com.example.demo.entity.Category;
import com.example.demo.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import com.example.demo.service.admin.AdminProductService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/admin/products")
public class AdminProductController {

    private final AdminProductService adminProductService;

    public AdminProductController(AdminProductService adminProductService) {
        this.adminProductService = adminProductService;
    }

    @PostMapping("/add")
    public ResponseEntity<?> addProduct(@RequestBody Map<String, Object> productRequest) {
        try {
            String name = asString(productRequest.get("name"));
            String description = asString(productRequest.get("description"));
            Double price = parseDouble(productRequest.get("price"), "price");
            Integer stock = parseInteger(productRequest.get("stock"), "stock");
            Integer categoryId = parseInteger(productRequest.get("categoryId"), "categoryId");
            String imageUrl = asString(productRequest.get("imageUrl"));
            String brand = asString(productRequest.get("brand"));

            Product addedProduct = adminProductService.addProductWithImage(name, description, price, stock, categoryId, imageUrl, brand);
            return ResponseEntity.status(HttpStatus.CREATED).body(addedProduct);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "Something went wrong"));
        }
    }

    @DeleteMapping("/delete/{productId}")
    public ResponseEntity<?> deleteProduct(@PathVariable("productId") Integer productId) {
        try {
            adminProductService.deleteProduct(productId);
            return ResponseEntity.status(HttpStatus.OK).body(Map.of("message", "Product deleted successfully"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage()));
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Cannot delete product because it is referenced by existing orders, carts, or wishlists."));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "Something went wrong"));
        }
    }

    @PutMapping("/modify/{productId}")
    public ResponseEntity<?> modifyProduct(@PathVariable("productId") Integer productId, @RequestBody Map<String, Object> productRequest) {
        try {
            String name = asString(productRequest.get("name"));
            String description = asString(productRequest.get("description"));
            Double price = productRequest.get("price") != null ? parseDouble(productRequest.get("price"), "price") : null;
            Integer stock = productRequest.get("stock") != null ? parseInteger(productRequest.get("stock"), "stock") : null;
            Integer categoryId = productRequest.get("categoryId") != null ? parseInteger(productRequest.get("categoryId"), "categoryId") : null;
            String imageUrl = asString(productRequest.get("imageUrl"));
            String brand = asString(productRequest.get("brand"));

            Product modified = adminProductService.modifyProduct(productId, name, description, price, stock, categoryId, imageUrl, brand);
            return ResponseEntity.status(HttpStatus.OK).body(modified);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "Something went wrong"));
        }
    }

    private static String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static Double parseDouble(Object value, String field) {
        if (value == null || String.valueOf(value).isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        try {
            return Double.valueOf(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid number for " + field);
        }
    }

    private static Integer parseInteger(Object value, String field) {
        if (value == null || String.valueOf(value).isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        if (value instanceof Number num) {
            double d = num.doubleValue();
            if (!Double.isFinite(d) || d != Math.rint(d)) {
                throw new IllegalArgumentException("Invalid integer for " + field);
            }
            return num.intValue();
        }
        try {
            return Integer.valueOf(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid integer for " + field);
        }
    }

    @PostMapping("/categories/add")
    public ResponseEntity<?> addCategory(HttpServletRequest request, @RequestBody Map<String, String> payload) {
        User adminUser = (User) request.getAttribute("authenticatedUser");
        if (adminUser == null || !adminUser.getRole().name().equals("ADMIN")) {
            return ResponseEntity.status(403).body(Map.of("error", "Access denied. Admin role required."));
        }
        String name = payload.get("categoryName");
        if (name == null || name.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Category name cannot be empty"));
        }
        try {
            Category category = adminProductService.addCategory(name.trim());
            return ResponseEntity.status(HttpStatus.CREATED).body(category);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "Something went wrong"));
        }
    }
}