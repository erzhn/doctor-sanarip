package com.telemedicine.system.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "doctors")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder   // ← ВАЖНО
public class Doctor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "user_id", referencedColumnName = "id")
    private User user;

    @Column(nullable = false)
    private String specialty;

    @Column(columnDefinition = "TEXT")
    private String bio;

    private Double rating = 0.0;

    @Column(name = "total_reviews")
    private Integer totalReviews = 0;

    @Column(name = "years_experience")
    private Integer yearsExperience = 0;

    @Column(name = "consultation_price")
    private Double consultationPrice = 0.0;

    @Column(name = "avatar_url")
    private String avatarUrl = "/images/default-doctor.png";

    @Column(name = "is_online")
    private Boolean isOnline = false;

    @Column(name = "languages")
    private String languages = "Русский";
}
