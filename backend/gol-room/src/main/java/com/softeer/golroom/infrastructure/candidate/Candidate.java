package com.softeer.golroom.infrastructure.candidate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// #23 이 Candidate 도메인을 완성하면 이 엔티티와 adapter만 교체 대상이다
@Getter
@Entity
@Table(name = "candidates")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Candidate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "board_id", nullable = false)
    private Long boardId;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private Integer price;

    @Column(name = "original_url", nullable = false, length = 2048)
    private String originalUrl;

    @Column(nullable = false)
    private boolean active;

    private Candidate(Long boardId, String title, Integer price, String originalUrl) {
        this.boardId = boardId;
        this.title = title;
        this.price = price;
        this.originalUrl = originalUrl;
        this.active = true;
    }

    public static Candidate of(Long boardId, String title, Integer price, String originalUrl) {
        return new Candidate(boardId, title, price, originalUrl);
    }

    public void deactivate() {
        this.active = false;
    }
}
