package com.softeer.golroom.board.domain;

import com.softeer.golroom.board.exception.BoardErrorCode;
import com.softeer.golroom.common.domain.BaseTimeEntity;
import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.user.domain.User;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "boards",
        uniqueConstraints = @UniqueConstraint(name = "uk_boards_code", columnNames = "code"))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Board extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = InviteCode.LENGTH)
    private String code;

    // 프론트엔드 방 만들기 화면이 maxLength 10 으로 막고 있다
    @Column(nullable = false, length = 10)
    private String name;

    @Column(nullable = false)
    private LocalDate startDate;

    @Column(nullable = false)
    private LocalDate endDate;

    @Column(nullable = false)
    private int headcount;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id")
    private User owner;

    // 사람이 아니라 방에 딸린 값 하나다. 참여자가 고치면 방 전체에 반영된다
    @ElementCollection
    @CollectionTable(name = "board_payment_method", joinColumns = @JoinColumn(name = "board_id"))
    @Enumerated(EnumType.STRING)
    // JdbcTypeCode 가 없으면 Hibernate 가 MySQL enum(...) 컬럼을 만든다
    // ddl-auto: update 는 기존 컬럼 타입을 바꾸지 않아, 값을 하나 고치면 운영 DB 를 직접 ALTER 해야 한다
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "payment_method", nullable = false, length = 20)
    private Set<PaymentMethod> paymentMethods = new LinkedHashSet<>();

    private Board(InviteCode code, String name, LocalDate startDate, LocalDate endDate,
                  int headcount, User owner) {
        this.code = code.value();
        this.name = name;
        this.startDate = startDate;
        this.endDate = endDate;
        this.headcount = headcount;
        this.owner = owner;
    }

    public static Board of(InviteCode code, String name, LocalDate startDate, LocalDate endDate,
                           int headcount, User owner) {
        if (!endDate.isAfter(startDate)) {
            throw new BusinessException(BoardErrorCode.INVALID_PERIOD);
        }
        return new Board(code, name, startDate, endDate, headcount, owner);
    }

    // 숙소 조회 URL 이 이 값으로 만들어진다. 가격이 총액이라 박 수가 곧 가격의 기준이다
    public int nights() {
        return (int) ChronoUnit.DAYS.between(startDate, endDate);
    }

    public void changePaymentMethods(Collection<PaymentMethod> methods) {
        this.paymentMethods.clear();
        this.paymentMethods.addAll(methods);
    }

    // Set.copyOf 는 순회 순서를 보장하지 않아 응답의 결제수단 순서가 요청마다 달라진다
    public Set<PaymentMethod> getPaymentMethods() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(paymentMethods));
    }
}
