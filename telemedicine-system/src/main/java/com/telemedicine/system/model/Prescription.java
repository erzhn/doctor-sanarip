package com.telemedicine.system.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Formula;

@Entity
@Table(name = "prescriptions")
@Getter
@Setter
@NoArgsConstructor
public class Prescription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "appointment_id", nullable = false)
    private Appointment appointment;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "medicine_id", nullable = false)
    private Medicine medicine;

    @Column(nullable = false, length = 200)
    private String dosage;

    @Column(length = 500)
    private String instructions;

    /** На сколько упаковок выписан рецепт. */
    @Column(nullable = false)
    private int quantity = 1;

    /** Последний день, когда по рецепту можно заказать лекарство. */
    @Column(name = "valid_until", nullable = false)
    private LocalDate validUntil;

    /** Сколько упаковок ещё не заказано. Отменённые заказы не считаются. */
    @Formula("""
            quantity - (select coalesce(sum(i.quantity), 0) from order_items i join orders o on o.id = i.order_id
                        where i.prescription_id = id and o.status <> 'CANCELLED')""")
    private int remaining;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public boolean isExpired() {
        return validUntil.isBefore(LocalDate.now());
    }

    /** По рецепту уже есть неотменённый заказ. */
    public boolean isOrdered() {
        return remaining < quantity;
    }
}
