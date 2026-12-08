package com.maharecruitment.gov.in.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Menu visible to a role at a given level (e.g. ROLE_AUDITOR at level 1).
 * Level 1 is the highest; higher numbers are lower levels.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "role_level_menu_mapping", uniqueConstraints = @UniqueConstraint(
        name = "uk_role_level_menu", columnNames = { "role_id", "level_no", "menu_id" }))
public class RoleLevelMenuMapping {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "role_id", nullable = false)
    private Role role;

    @Column(name = "level_no", nullable = false)
    private Integer levelNo;

    @ManyToOne(optional = false)
    @JoinColumn(name = "menu_id", nullable = false)
    private MstMenu menu;

    public RoleLevelMenuMapping(Role role, Integer levelNo, MstMenu menu) {
        this.role = role;
        this.levelNo = levelNo;
        this.menu = menu;
    }
}
