package com.fintrack.category.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity(name = "CoreCategoryAlias")
@Table(name = "category_aliases", schema = "category")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CategoryAlias {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Category category;

    @Column(nullable = false, length = 100)
    private String alias;

    @Column(name = "alias_slug", nullable = false, length = 100, unique = true)
    private String aliasSlug;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
