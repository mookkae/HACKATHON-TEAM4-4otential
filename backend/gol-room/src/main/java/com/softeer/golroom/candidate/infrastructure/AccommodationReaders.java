package com.softeer.golroom.candidate.infrastructure;

import com.softeer.golroom.candidate.domain.Platform;
import com.softeer.golroom.candidate.exception.CandidateErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

// 지원 플랫폼이 늘면 AccommodationReader 구현을 하나 더 만들면 된다.
// 아고다 구현은 만들지 않는다. 매칭에 실패하면 지원하지 않는 링크임을 알린다
@Component
public class AccommodationReaders {

    private final Map<Platform, AccommodationReader> readers = new EnumMap<>(Platform.class);

    public AccommodationReaders(List<AccommodationReader> readers) {
        readers.forEach(reader -> this.readers.put(reader.platform(), reader));
    }

    public AccommodationReader of(Platform platform) {
        AccommodationReader reader = readers.get(platform);
        if (reader == null) {
            throw new BusinessException(CandidateErrorCode.UNSUPPORTED_LINK);
        }
        return reader;
    }
}
