package com.autoxpress.service;

import com.autoxpress.dto.ProductForm;
import com.autoxpress.entity.Category;
import com.autoxpress.entity.Product;
import com.autoxpress.exception.BusinessException;
import com.autoxpress.exception.ResourceNotFoundException;
import com.autoxpress.repository.CategoryRepository;
import com.autoxpress.repository.ProductRepository;
import com.autoxpress.security.AppUserDetails;
import com.autoxpress.util.Text;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProductService {

    private static final int PAGE_SIZE = 10;
    private static final Map<String, String> IMAGE_TYPES = Map.of(
            "image/jpeg", ".jpg", "image/png", ".png", "image/webp", ".webp");

    private final ProductRepository products;
    private final CategoryRepository categories;
    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final Path uploadDir;

    public ProductService(ProductRepository products, CategoryRepository categories, JdbcTemplate jdbc,
                          AuditService audit, @Value("${app.upload-dir:uploads}") String uploadDir) {
        this.products = products;
        this.categories = categories;
        this.jdbc = jdbc;
        this.audit = audit;
        this.uploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @Transactional(readOnly = true)
    public Page<Product> search(String q, int category, String status, int page) {
        String cleanStatus = "active".equals(status) || "inactive".equals(status) ? status : "all";
        String text = q == null ? "" : q.trim();
        return products.search(text, (short) Math.max(category, 0), cleanStatus,
                PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by("name").ascending()));
    }

    @Transactional(readOnly = true)
    public Product get(Long id) {
        return products.findById(id).orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }

    @Transactional(readOnly = true)
    public List<Category> categories() {
        return categories.findAllByOrderByNameAsc();
    }

    @Transactional(readOnly = true)
    public boolean isTireCategory(Short categoryId) {
        return categoryId != null && categories.findById(categoryId)
                .map(c -> "Tires".equalsIgnoreCase(c.getName())).orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean skuTaken(String sku, Long excludeId) {
        String clean = sku == null ? "" : sku.trim();
        return excludeId == null
                ? products.existsBySkuIgnoreCase(clean)
                : products.existsBySkuIgnoreCaseAndIdNot(clean, excludeId);
    }

    @Transactional
    public Product create(ProductForm form, MultipartFile image, AppUserDetails actor) {
        Product p = new Product();
        apply(form, p);
        p.setImagePath(storeImage(image));
        products.save(p);
        audit.log(actor.getId(), actor.getUsername(), "PRODUCT_CREATED", "products", p.getId(), detail("sku", p.getSku()), null);
        return p;
    }

    @Transactional
    public Product update(Long id, ProductForm form, MultipartFile image, AppUserDetails actor) {
        Product p = get(id);
        BigDecimal oldPrice = p.getResalePrice();
        apply(form, p);
        String newImage = storeImage(image);
        if (newImage != null) {
            deleteImage(p.getImagePath());
            p.setImagePath(newImage);
        }
        if (oldPrice.compareTo(p.getResalePrice()) != 0) {
            // lets the database price-audit trigger record who changed the price
            jdbc.queryForObject("SELECT set_config('app.current_user', ?, true)", String.class, actor.getUsername());
        }
        audit.log(actor.getId(), actor.getUsername(), "PRODUCT_UPDATED", "products", p.getId(), detail("sku", p.getSku()), null);
        return p;
    }

    @Transactional
    public Product setActive(Long id, boolean active, AppUserDetails actor) {
        Product p = get(id);
        if (active == false && p.getQuantityOnHand() > 0) {
            throw new BusinessException(p.getName() + " still has " + p.getQuantityOnHand()
                    + " unit(s) in stock. Sell or adjust the stock to zero before deactivating it.");
        }
        p.setActive(active);
        audit.log(actor.getId(), actor.getUsername(), active ? "PRODUCT_ACTIVATED" : "PRODUCT_DEACTIVATED",
                "products", p.getId(), detail("sku", p.getSku()), null);
        return p;
    }

    private void apply(ProductForm form, Product p) {
        Category category = categories.findById(form.getCategoryId())
                .orElseThrow(() -> new BusinessException("The chosen category does not exist."));
        p.setSku(form.getSku().trim().toUpperCase());
        p.setName(form.getName().trim());
        p.setCategory(category);
        p.setBrand(Text.blankToNull(form.getBrand()));
        p.setItemCondition(form.getItemCondition());
        p.setTireSize("Tires".equalsIgnoreCase(category.getName()) ? Text.blankToNull(form.getTireSize()) : null);
        p.setSpecs(Text.blankToNull(form.getSpecs()));
        p.setReorderLevel(form.getReorderLevel());
        p.setResalePrice(form.getResalePrice());
        p.setWarrantyMonths(form.getWarrantyMonths());
    }

    /** Saves an uploaded picture under uploads/ and returns the new file name, or null when none was chosen. */
    private String storeImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        String extension = IMAGE_TYPES.get(file.getContentType());
        if (extension == null) {
            throw new BusinessException("The picture must be a JPG, PNG or WEBP image.");
        }
        try {
            Files.createDirectories(uploadDir);
            String name = UUID.randomUUID() + extension;
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, uploadDir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
            }
            return name;
        } catch (IOException e) {
            throw new BusinessException("The picture could not be saved. Please try again.");
        }
    }

    private void deleteImage(String name) {
        if (name == null) {
            return;
        }
        try {
            Files.deleteIfExists(uploadDir.resolve(name).normalize());
        } catch (IOException e) {
            // an old picture left behind is harmless
        }
    }

    private Map<String, Object> detail(String key, Object value) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put(key, value);
        return m;
    }
}
