package com.softeer.golroom.board.domain;

import java.security.SecureRandom;
import java.util.regex.Pattern;

// Board.of 는 code 와 name 이 둘 다 String 이라 뒤바꿔 넣어도 컴파일된다
// 값 객체로 세워 그 자리를 타입으로 막고, 알파벳과 길이 규칙도 여기에 둔다
public record InviteCode(String value) {

    public static final int LENGTH = 12;

    private static final char[] ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
    private static final Pattern FORMAT = Pattern.compile("[A-HJ-NP-Z2-9]{" + LENGTH + "}");
    private static final SecureRandom RANDOM = new SecureRandom();

    public InviteCode {
        if (value == null || !FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("초대 코드 형식이 아닙니다: " + value);
        }
    }

    public static InviteCode issue() {
        StringBuilder code = new StringBuilder(LENGTH);

        for (int index = 0; index < LENGTH; index++) {
            code.append(ALPHABET[RANDOM.nextInt(ALPHABET.length)]);
        }

        return new InviteCode(code.toString());
    }
}
