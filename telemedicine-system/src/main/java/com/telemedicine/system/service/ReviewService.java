package com.telemedicine.system.service;

import com.telemedicine.system.model.Doctor;
import com.telemedicine.system.model.Review;
import com.telemedicine.system.repository.DoctorRepository;
import com.telemedicine.system.repository.ReviewRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ReviewService {

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private DoctorRepository doctorRepository;

    @Transactional
    public Review createReview(Review review) {
        Review savedReview = reviewRepository.save(review);
        updateDoctorRating(review.getDoctor().getId());
        return savedReview;
    }

    public List<Review> findByDoctorId(Long doctorId) {
        return reviewRepository.findByDoctorIdOrderByCreatedAtDesc(doctorId);
    }

    private void updateDoctorRating(Long doctorId) {
        List<Review> reviews = reviewRepository.findByDoctorIdOrderByCreatedAtDesc(doctorId);
        if (!reviews.isEmpty()) {
            double avgRating = reviews.stream()
                    .mapToInt(Review::getRating)
                    .average()
                    .orElse(0.0);

            Doctor doctor = doctorRepository.findById(doctorId).orElse(null);
            if (doctor != null) {
                doctor.setRating(Math.round(avgRating * 10.0) / 10.0);
                doctor.setTotalReviews(reviews.size());
                doctorRepository.save(doctor);
            }
        }
    }
}