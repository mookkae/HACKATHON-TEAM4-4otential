package com.softeer.golroom.candidate.domain;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// 같은 숙소를 가리키는 후보들. 사이트를 한 번만 읽고 결과를 각 방에 나눠 반영하는 일이 여기 산다.
// 서비스에 두면 스트림 체인과 Map 조립 사이에 규칙이 숨는다
public final class StayCandidates {

    private final AccommodationLink link;
    private final List<RoomCandidate> candidates;

    private StayCandidates(AccommodationLink link, List<RoomCandidate> candidates) {
        this.link = link;
        this.candidates = candidates;
    }

    // 숙소가 다른 카드를 한 묶음에 넣으면 한쪽 방을 다른 쪽 목록에서 찾게 된다.
    //
    // 예전 기준인지는 보지 않는다. 일정이 그대로여도 사이트에서 방값이 바뀌고 방이 나가는데,
    // isStaleFor 는 조회 기준이 달라진 것만 잡아서 그 경우를 영영 놓친다.
    // 들어온 순서를 유지한다 — 오래 안 읽은 카드가 앞에 있으면 예산이 끝나도 그쪽이 먼저 읽힌다
    public static List<StayCandidates> groupAll(List<RoomCandidate> candidates) {
        Map<AccommodationLink, List<RoomCandidate>> grouped = new LinkedHashMap<>();
        for (RoomCandidate candidate : candidates) {
            AccommodationLink key =
                    new AccommodationLink(candidate.getPlatform(), candidate.getExternalStayId());
            grouped.computeIfAbsent(key, ignored -> new ArrayList<>()).add(candidate);
        }

        List<StayCandidates> groups = new ArrayList<>();
        grouped.forEach((key, value) -> groups.add(new StayCandidates(key, value)));
        return groups;
    }

    public AccommodationLink link() {
        return link;
    }

    public int size() {
        return candidates.size();
    }

    // 여기서 예외를 던지면 앞서 반영한 카드는 커밋되고 응답만 0 이 되어,
    // 바뀌었는데 안 바뀌었다고 말하게 된다
    // 방이 목록에 없으면 마감으로 본다. 조건을 달아 건너뛰면 일정을 바꾸지 않는 한
    // 진짜 마감된 방을 영영 잡지 못한다. 다음번에 다시 보이면 refresh 가 되살린다
    public int refreshFrom(ParsedStay stay, String linkUrl, StayQuery pricedFor,
                           LocalDateTime checkedAt) {
        int handled = 0;
        for (RoomCandidate candidate : candidates) {
            Optional<ParsedRoom> found = stay.findRoom(candidate.getExternalRoomId());

            boolean touched = found
                    .map(room -> apply(candidate, stay, room, linkUrl, pricedFor, checkedAt))
                    .orElseGet(() -> {
                        candidate.markUnavailableFor(linkUrl, pricedFor, checkedAt);
                        return true;
                    });
            if (touched) {
                handled++;
            }
        }
        return handled;
    }

    private boolean apply(RoomCandidate candidate, ParsedStay stay, ParsedRoom room,
                          String linkUrl, StayQuery pricedFor, LocalDateTime checkedAt) {
        // 조회 조건이 바뀌면 가격은 크게 달라지는 것이 정상이다 — 총액이라 2박이 10박이 되면 다섯 배다.
        // 그 카드까지 값 검사로 막으면 일정을 크게 바꿨을 때 영영 갱신되지 않는다
        if (!candidate.isStaleFor(pricedFor) && !candidate.accepts(room)) {
            return false;
        }
        candidate.refresh(stay, room, linkUrl, pricedFor, checkedAt);
        return true;
    }

}
