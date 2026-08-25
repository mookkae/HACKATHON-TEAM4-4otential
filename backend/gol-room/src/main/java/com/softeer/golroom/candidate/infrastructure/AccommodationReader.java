package com.softeer.golroom.candidate.infrastructure;

import com.softeer.golroom.candidate.domain.AccommodationLink;
import com.softeer.golroom.candidate.domain.ParsedStay;
import com.softeer.golroom.candidate.domain.Platform;
import com.softeer.golroom.candidate.domain.StayQuery;
import java.net.URI;

public interface AccommodationReader {

    Platform platform();

    ParsedStay read(AccommodationLink link, StayQuery query);

    // read 를 url 과 parse 로 나눠 두면 테스트가 저장한 응답을 parse 에 직접 넣을 수 있다
    URI url(AccommodationLink link, StayQuery query);

    ParsedStay parse(String html);
}
