package com.telemedicine.system.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "doctors")
@Getter
@Setter
@NoArgsConstructor
public class Doctor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "specialty_id", nullable = false)
    private Specialty specialty;

    @Column(columnDefinition = "TEXT")
    private String bio;

    @Column(name = "years_experience", nullable = false)
    private int yearsExperience;

    @Column(name = "consultation_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal consultationPrice = BigDecimal.ZERO;

    @Column(nullable = false, length = 120)
    private String languages = "Русский";

    @Column(nullable = false, precision = 2, scale = 1)
    private BigDecimal rating = BigDecimal.ZERO;

    @Column(name = "total_reviews", nullable = false)
    private int totalReviews;

    /** Пациенты видят врача только после проверки администратором. */
    @Column(nullable = false)
    private boolean approved;

    /** У нового врача стоимость 0, пока он не заполнит профиль. */
    public boolean isPriceSpecified() {
        return consultationPrice.signum() > 0;
    }
}
