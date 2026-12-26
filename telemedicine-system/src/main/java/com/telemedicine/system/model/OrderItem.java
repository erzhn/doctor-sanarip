package com.telemedicine.system.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "order_items")
@Getter
@Setter
@NoArgsConstructor
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private MedicineOrder order;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "medicine_id", nullable = false)
    private Medicine medicine;

    /** Рецепт, по которому отпущено лекарство. Для безрецептурных null. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "prescription_id")
    private Prescription prescription;

    /** Цена на момент заказа: не меняется вместе со справочником. */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private int quantity;

    OrderItem(MedicineOrder order, Medicine medicine, int quantity, Prescription prescription) {
        this.order = order;
        this.medicine = medicine;
        this.price = medicine.getPrice();
        this.quantity = quantity;
        this.prescription = prescription;
    }

    public BigDecimal getSum() {
        return price.multiply(BigDecimal.valueOf(quantity));
    }
}
