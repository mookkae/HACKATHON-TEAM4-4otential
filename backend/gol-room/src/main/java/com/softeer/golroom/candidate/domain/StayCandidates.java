package com.softeer.golroom.candidate.domain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 같은 숙소를 가리키는 후보들. 사이트를 한 번만 읽고 결과를 각 방에 나눠 반영하는 일이 여기 산다.
// 서비스에 두면 스트림 체인과 Map 조립 사이에 규칙이 숨는다
public final class StayCandidates {

    private final AccommodationLink link;
    private final List<RoomCandidate> candidates;

    private StayCandidates(AccommodationLink link, List<RoomCandidate> candidates) {
        this.link = link;
        this.candidates = candidates;
    }

    // 숙소가 다른 카드를 한 묶음에 넣으면 한쪽 방을 다른 쪽 목록에서 찾게 된다
    public static List<StayCandidates> groupStale(List<RoomCandidate> candidates,
                                                  StayQuery current) {
        Map<AccommodationLink, List<RoomCandidate>> grouped = new LinkedHashMap<>();
        for (RoomCandidate candidate : candidates) {
            if (!candidate.isStaleFor(current)) {
                continue;
            }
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
    public int refreshFrom(ParsedStay stay, String linkUrl, StayQuery pricedFor) {
        for (RoomCandidate candidate : candidates) {
            stay.findRoom(candidate.getExternalRoomId())
                    .ifPresentOrElse(
                            room -> candidate.refresh(stay, room, linkUrl, pricedFor),
                            () -> candidate.markUnavailableFor(linkUrl, pricedFor));
        }
        return candidates.size();
    }
}
