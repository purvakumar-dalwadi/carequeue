package com.carequeue.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "clinic")
@Getter
@Setter
@NoArgsConstructor
public class Clinic {
    @Id
    private Short id = 1;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(columnDefinition = "text")
    private String address;

    @Column(name = "contact_number", length = 30)
    private String contactNumber;

    @Column(length = 255)
    private String email;

    @Column(nullable = false, length = 64)
    private String timezone = "Asia/Kolkata";

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "working_hours_json", nullable = false, columnDefinition = "jsonb")
    private String workingHoursJson = "{\"mon_sat\":\"09:00-20:00\"}";

    @Column(name = "slot_hold_duration_minutes", nullable = false)
    private Integer slotHoldDurationMinutes = 10;

    @Column(name = "early_check_in_minutes", nullable = false)
    private Integer earlyCheckInMinutes = 30;

    @Column(name = "late_check_in_grace_minutes", nullable = false)
    private Integer lateCheckInGraceMinutes = 15;

    @Column(name = "default_max_walk_ins_per_day", nullable = false)
    private Integer defaultMaxWalkInsPerDay = 20;

    @Column(name = "online_payment_enabled", nullable = false)
    private Boolean onlinePaymentEnabled = true;

    @Column(name = "pay_at_clinic_enabled", nullable = false)
    private Boolean payAtClinicEnabled = true;

    @Column(name = "cancellation_cutoff_hours", nullable = false)
    private Integer cancellationCutoffHours = 2;

    @Column(name = "walk_in_aging_threshold_minutes", nullable = false)
    private Integer walkInAgingThresholdMinutes = 30;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
