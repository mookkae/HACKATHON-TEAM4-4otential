package com.softeer.golroom.common.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.softeer.golroom.support.IntegrationTestSupport;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class BaseTimeEntityTest extends IntegrationTestSupport {

    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("저장하면 생성 시각과 수정 시각이 자동으로 채워진다")
    void fillsTimestampsOnPersist() {
        LocalDateTime before = LocalDateTime.now();

        AuditingTestEntity entity = new AuditingTestEntity("여행");
        entityManager.persist(entity);
        entityManager.flush();

        assertThat(entity.getCreatedAt()).isNotNull();
        assertThat(entity.getUpdatedAt()).isNotNull();
        assertThat(entity.getCreatedAt()).isAfterOrEqualTo(before);
    }

    @Test
    @DisplayName("수정하면 수정 시각이 생성 시각보다 뒤로 간다")
    void updatesModifiedTimeOnChange() {
        AuditingTestEntity entity = new AuditingTestEntity("여행");
        entityManager.persist(entity);
        entityManager.flush();
        LocalDateTime createdAt = entity.getCreatedAt();

        entity.rename("바뀐 여행");
        entityManager.flush();

        assertThat(entity.getUpdatedAt()).isAfterOrEqualTo(createdAt);
    }
}
