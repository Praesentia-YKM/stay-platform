package com.stay.domain.user;

import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.regex.Pattern;

public final class PasswordPolicy {

    private static final int MIN_LEN = 8;
    private static final int MAX_LEN = 16;
    private static final Pattern ALLOWED =
        Pattern.compile("^[A-Za-z0-9!@#$%^&*()_\\-+=\\[\\]{};:'\",.<>/?\\\\|`~]+$");

    private PasswordPolicy() {}

    public static void validate(String rawPw, LocalDate birthDate) {
        if (rawPw == null || rawPw.length() < MIN_LEN || rawPw.length() > MAX_LEN) {
            throw new CoreException(ErrorType.BAD_REQUEST, "비밀번호는 8~16자여야 합니다.");
        }
        if (!ALLOWED.matcher(rawPw).matches()) {
            throw new CoreException(ErrorType.BAD_REQUEST, "비밀번호에 허용되지 않은 문자가 포함되어 있습니다.");
        }
        if (containsBirthDate(rawPw, birthDate)) {
            throw new CoreException(ErrorType.BAD_REQUEST, "비밀번호에 생년월일을 포함할 수 없습니다.");
        }
    }

    private static boolean containsBirthDate(String pw, LocalDate birth) {
        if (birth == null) return false;
        String yyyyMMdd = birth.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String yyMMdd = birth.format(DateTimeFormatter.ofPattern("yyMMdd"));
        String mmdd = birth.format(DateTimeFormatter.ofPattern("MMdd"));
        String yyyy = birth.format(DateTimeFormatter.ofPattern("yyyy"));
        return pw.contains(yyyyMMdd) || pw.contains(yyMMdd)
            || pw.contains(mmdd) || pw.contains(yyyy);
    }
}
