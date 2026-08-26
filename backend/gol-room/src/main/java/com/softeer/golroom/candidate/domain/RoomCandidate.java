package com.softeer.golroom.candidate.domain;

import com.softeer.golroom.candidate.exception.CandidateErrorCode;
import com.softeer.golroom.common.domain.BaseTimeEntity;
import com.softeer.golroom.common.exception.BusinessException;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Entity
@Table(name = "room_candidates",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_room_candidates_board_platform_room",
                columnNames = {"board_code", "platform", "external_room_id"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RoomCandidate extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // boards.code 에 유니크 제약이 있어 자연키로 쓴다. 도메인 경계를 넘는 연관관계를 만들지 않는다
    @Column(name = "board_code", nullable = false, length = 12)
    private String boardCode;

    @Enumerated(EnumType.STRING)
    // JdbcTypeCode 가 없으면 Hibernate 가 MySQL enum(...) 컬럼을 만들고,
    // ddl-auto: update 는 그 타입을 나중에 바꿔 주지 않는다
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private Platform platform;

    @Column(name = "external_stay_id", nullable = false, length = 64)
    private String externalStayId;

    @Column(name = "external_room_id", nullable = false, length = 64)
    private String externalRoomId;

    @Column(nullable = false, length = 200)
    private String stayName;

    @Column(nullable = false, length = 200)
    private String roomName;

    @Column(length = 300)
    private String address;

    @Column(length = 200)
    private String locationDescription;

    private Double latitude;

    private Double longitude;

    @Column(length = 500)
    private String imageUrl;

    @Column(nullable = false, length = 1000)
    private String linkUrl;

    // updatedAt 으로 대신할 수 없다 — 후보를 지우거나 되살릴 때도 올라가 "언제 읽었나" 와 어긋난다
    private LocalDateTime checkedAt;

    // 두 컬럼이 모두 null 이면 Hibernate 가 이 필드를 null 로 돌려준다
    @Embedded
    @AttributeOverride(name = "totalWon", column = @Column(name = "total_won"))
    @AttributeOverride(name = "originalWon", column = @Column(name = "original_won"))
    private RoomPrice price;

    @Embedded
    @AttributeOverride(name = "checkInText", column = @Column(name = "check_in_text", length = 60))
    @AttributeOverride(name = "checkInFrom", column = @Column(name = "check_in_from"))
    @AttributeOverride(name = "checkOutText", column = @Column(name = "check_out_text", length = 60))
    @AttributeOverride(name = "checkOutUntil", column = @Column(name = "check_out_until"))
    private CheckInOut checkInOut;

    @Embedded
    @AttributeOverride(name = "free", column = @Column(name = "free_cancellation", nullable = false))
    @AttributeOverride(name = "text", column = @Column(name = "cancel_policy_text", length = 200))
    private CancellationPolicy cancellationPolicy;

    // 링크를 다시 부르지 않으면 되살릴 수 없어 카드에 남긴다
    @ElementCollection
    @CollectionTable(name = "room_candidate_amenities",
            joinColumns = @JoinColumn(name = "candidate_id"))
    @Column(name = "amenity", nullable = false, length = 60)
    private List<String> amenities = new ArrayList<>();

    @Column(length = 200)
    private String benefit;

    @Column(nullable = false)
    private boolean soldOut;

    @Column(name = "registrant_id", nullable = false)
    private Long registrantId;

    // 이 카드의 값이 어느 조회 기준으로 매겨졌는지. 방 설정이 바뀌면 여기와 달라진다.
    // 컬럼 이름을 못박지 않으면 check_in_text 계열과 헷갈리는 이름이 만들어진다
    @Embedded
    @AttributeOverride(name = "checkIn", column = @Column(name = "priced_check_in"))
    @AttributeOverride(name = "checkOut", column = @Column(name = "priced_check_out"))
    @AttributeOverride(name = "guests", column = @Column(name = "priced_guests"))
    private StayQuery pricedFor;

    // 지워도 행을 남긴다. 표와 코멘트가 candidateId 로만 후보를 가리켜서,
    // 행이 사라지면 마감된 투표의 결과와 남은 코멘트가 갈 곳을 잃는다
    @Column(nullable = false)
    private boolean deleted;

    public static RoomCandidate fromLink(String boardCode, AccommodationLink link,
                                         ParsedStay stay, ParsedRoom room,
                                         String linkUrl, Long registrantId, StayQuery pricedFor) {
        RoomCandidate candidate = new RoomCandidate();
        candidate.boardCode = boardCode;
        candidate.platform = link.platform();
        candidate.externalStayId = link.stayId();
        candidate.externalRoomId = room.externalRoomId();
        candidate.registrantId = registrantId;
        // 화면이 "최화진 등록 · 방금 전" 을 이미 그려서 확인 시각까지 적으면 같은 순간이 두 번 나온다
        candidate.refresh(stay, room, linkUrl, pricedFor, null);
        return candidate;
    }

    // unmodifiableList 는 감싸기만 해서 지연 로딩 목록이 그대로 밖으로 나간다.
    // 트랜잭션이 끝난 뒤 직렬화되면서 터지므로 여기서 값을 떠 담는다
    public List<String> getAmenities() {
        return List.copyOf(amenities);
    }

    public void remove(Long userId, Long boardOwnerId) {
        // 상태를 먼저 본다. 이미 지워진 카드에 권한 문구를 돌려주면 왜 실패했는지 어긋난다
        if (deleted) {
            throw new BusinessException(CandidateErrorCode.CANDIDATE_NOT_FOUND);
        }
        ensureManagedBy(userId, boardOwnerId, CandidateErrorCode.NOT_REMOVABLE);
        this.deleted = true;
    }

    // 지워졌는데 매진일 수 있다. 화면에는 한 가지만 뜨므로 여기서 우선순위를 못박는다 —
    // 우리가 지운 사실이 등록 시점에 읽어 둔 플랫폼 재고보다 확실하다
    public CandidateAvailability availability() {
        if (deleted) {
            return CandidateAvailability.DELETED;
        }
        return soldOut ? CandidateAvailability.SOLD_OUT : CandidateAvailability.AVAILABLE;
    }

    // 되살리기는 새 등록이 아니라 원상복구다. 등록자와 등록 시각(createdAt)은 건드리지 않는다
    public void restore(Long userId, Long boardOwnerId, ParsedStay stay, ParsedRoom room,
                        String linkUrl, StayQuery pricedFor, LocalDateTime checkedAt) {
        if (!deleted) {
            throw new BusinessException(CandidateErrorCode.DUPLICATE_CANDIDATE);
        }
        ensureManagedBy(userId, boardOwnerId, CandidateErrorCode.NOT_RESTORABLE);
        refresh(stay, room, linkUrl, pricedFor, checkedAt);
        this.deleted = false;
    }

    // 지워져 있는 동안 가격과 품절 여부가 바뀐다. 되살릴 때 링크를 다시 읽은 값으로 덮는다
    // 기준을 모르는 카드(이 기능 이전에 등록된 것)도 예전 기준으로 본다
    public boolean isStaleFor(StayQuery current) {
        return pricedFor == null || !pricedFor.equals(current);
    }

    private static final int IMPLAUSIBLE_MULTIPLE = 10;

    // 사이트가 마크업을 바꾸면 파싱은 성공한 채로 값만 틀릴 수 있다.
    // 그럴듯한 오답으로 덮으면 예전 값이 사라져 되돌릴 방법이 없어, 확신이 없으면 손대지 않는다
    public boolean accepts(ParsedRoom room) {
        if (room.name() == null || room.name().isBlank()) {
            return false;
        }
        if (room.soldOut()) {
            return true;
        }
        return isPlausiblePrice(room.price() == null ? null : room.price().totalWon());
    }

    private boolean isPlausiblePrice(Long incoming) {
        if (incoming == null || incoming <= 0) {
            return false;
        }
        // 막으면 품절이던 카드(가격 없음)가 영영 되살아나지 못한다
        if (price == null || price.totalWon() == null || price.totalWon() == 0) {
            return true;
        }
        long before = price.totalWon();
        return incoming <= before * IMPLAUSIBLE_MULTIPLE
                && incoming * IMPLAUSIBLE_MULTIPLE >= before;
    }

    public void refresh(ParsedStay stay, ParsedRoom room, String linkUrl, StayQuery pricedFor,
                        LocalDateTime checkedAt) {
        this.stayName = stay.name();
        this.roomName = room.name();
        this.address = stay.address();
        this.locationDescription = stay.locationDescription();
        this.latitude = stay.latitude();
        this.longitude = stay.longitude();
        this.imageUrl = room.imageUrl() != null ? room.imageUrl() : stay.imageUrl();
        this.linkUrl = linkUrl;
        this.price = room.price();
        this.checkInOut = room.checkInOut();
        this.cancellationPolicy = room.cancellationPolicy();
        this.amenities.clear();
        this.amenities.addAll(stay.amenities());
        this.benefit = room.benefit();
        this.soldOut = room.soldOut();
        this.pricedFor = pricedFor;
        this.checkedAt = checkedAt;
    }

    // 가격을 남기면 예전 기준 값이 최신인 척하고, 기준을 안 적으면 다음 요청에서 또 대상이 된다
    public void markUnavailableFor(String linkUrl, StayQuery pricedFor, LocalDateTime checkedAt) {
        this.linkUrl = linkUrl;
        this.price = null;
        this.soldOut = true;
        this.pricedFor = pricedFor;
        this.checkedAt = checkedAt;
    }

    // 지우기 실패와 되살리기 실패는 사용자에게 다른 문장이어야 해서 에러 코드를 받는다
    private void ensureManagedBy(Long userId, Long boardOwnerId, CandidateErrorCode errorCode) {
        if (userId.equals(boardOwnerId) || userId.equals(registrantId)) {
            return;
        }
        throw new BusinessException(errorCode);
    }
}
