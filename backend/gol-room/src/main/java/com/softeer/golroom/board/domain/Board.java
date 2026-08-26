package com.softeer.golroom.board.domain;

import com.softeer.golroom.board.exception.BoardErrorCode;
import com.softeer.golroom.common.domain.BaseTimeEntity;
import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.user.domain.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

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

    @Embedded
    private TravelPeriod period;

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

    private Board(InviteCode code, String name, TravelPeriod period, int headcount, User owner) {
        this.code = code.value();
        this.name = name;
        this.period = period;
        this.headcount = headcount;
        this.owner = owner;
    }

    // 지난 날짜는 값 자체의 문제가 아니라 "지금 만들 수 있는가"의 문제다.
    // 시간이 흐르면 정상으로 만든 방도 과거가 되므로 이 검사는 생성 시점에만 있다
    public static Board of(InviteCode code, String name, TravelPeriod period,
                           int headcount, User owner, LocalDate today) {
        if (period.startsBefore(today)) {
            throw new BusinessException(BoardErrorCode.PAST_START_DATE);
        }
        return new Board(code, name, period, headcount, owner);
    }

    // 숙소 조회 URL 이 이 값으로 만들어진다. 가격이 총액이라 박 수가 곧 가격의 기준이다
    public int nights() {
        return period.nights();
    }

    // 끝났다는 것은 저장된 상태가 아니라 오늘과 비교해 나오는 값이다. 플래그를 두면
    // 그 값을 바꿔 줄 배치가 필요해지고, 배치가 밀리면 방이 잘못된 상태로 열려 있게 된다
    public void ensureOngoingOn(LocalDate today) {
        if (period.hasEndedOn(today)) {
            throw new BusinessException(BoardErrorCode.BOARD_ENDED);
        }
    }

    // 정원을 가진 쪽이 판정한다. 명단은 매핑으로 들고 있지 않아 넘겨받는다
    public void ensureHasRoomFor(BoardMembers members) {
        if (members.size() >= headcount) {
            throw new BusinessException(BoardErrorCode.HEADCOUNT_EXCEEDED);
        }
    }

    // 오늘 기준 판정이라 today 를 받는다. 엔티티가 시계를 직접 읽으면 테스트가 시계에 묶인다
    public void changeSettings(TravelPeriod period, int headcount, LocalDate today,
                               BoardMembers members) {
        if (period.startsBefore(today)) {
            throw new BusinessException(BoardErrorCode.PAST_START_DATE);
        }
        if (headcount < members.size()) {
            throw new BusinessException(BoardErrorCode.HEADCOUNT_BELOW_MEMBERS);
        }
        this.period = period;
        this.headcount = headcount;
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
