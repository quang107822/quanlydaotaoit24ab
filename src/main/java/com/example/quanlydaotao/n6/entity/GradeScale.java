package com.example.quanlydaotao.n6.entity;

import java.math.BigDecimal;
import java.util.UUID;

import org.hibernate.annotations.Immutable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

@Entity
@Immutable
@Table(name = "grade_scales")
@Getter
public class GradeScale {

    @Id
    private UUID id;

    @Column(name = "scale_code")
    private String scaleCode;

    @Column(name = "min_score", precision = 4, scale = 2)
    private BigDecimal minScore;

    @Column(name = "max_score", precision = 4, scale = 2)
    private BigDecimal maxScore;

    @Column(name = "letter_grade")
    private String letterGrade;

    @Column(name = "gpa_value", precision = 3, scale = 2)
    private BigDecimal gpaValue;

    @Column(name = "is_pass")
    private Boolean isPass;

    @Column(name = "is_active")
    private Boolean isActive;
}
