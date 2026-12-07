package com.autoxpress.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "products")
@Getter
@Setter
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String sku;

    @Column(nullable = false)
    private String name;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    private String brand;

    @Column(name = "condition", nullable = false)
    private String itemCondition = "NEW";

    @Column(name = "tire_size")
    private String tireSize;

    private String specs;

    @Column(name = "image_path")
    private String imagePath;

    /** Changed only by the database stock triggers, never by the application. */
    @Column(name = "quantity_on_hand", insertable = false, updatable = false)
    private int quantityOnHand;

    @Column(name = "reorder_level", nullable = false)
    private int reorderLevel = 5;

    /** Set only when an import batch is received. */
    @Column(name = "average_cost", insertable = false, updatable = false)
    private BigDecimal averageCost = BigDecimal.ZERO;

    @Column(name = "resale_price", nullable = false)
    private BigDecimal resalePrice = BigDecimal.ZERO;

    @Column(name = "warranty_months", nullable = false)
    private short warrantyMonths;

    @Column(nullable = false)
    private boolean active = true;

    @Version
    private Long version;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;
}
