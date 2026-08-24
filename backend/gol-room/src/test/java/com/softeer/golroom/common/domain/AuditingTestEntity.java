package com.softeer.golroom.common.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "auditing_test_entity")
class AuditingTestEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    protected AuditingTestEntity() {
    }

    AuditingTestEntity(String name) {
        this.name = name;
    }

    void rename(String name) {
        this.name = name;
    }
}
