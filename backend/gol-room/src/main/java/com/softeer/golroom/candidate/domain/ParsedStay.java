package com.softeer.golroom.candidate.domain;

import java.util.List;

public record ParsedStay(
        String name,
        String address,
        String locationDescription,
        Double latitude,
        Double longitude,
        String imageUrl,
        List<String> amenities,
        List<ParsedRoom> rooms
) {}
