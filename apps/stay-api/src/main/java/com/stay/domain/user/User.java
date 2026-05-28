package com.stay.domain.user;

import com.stay.domain.BaseEntity;
import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.LocalDate;
import java.util.regex.Pattern;

@Entity
@Table(name = "users")
@Getter
public class User extends BaseEntity {

    private static final Pattern LOGIN_ID = Pattern.compile("^[A-Za-z0-9]+$");
    private static final Pattern EMAIL =
        Pattern.compile("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE = Pattern.compile("^010-\\d{4}-\\d{4}$");

    @Column(unique = true, nullable = false, length = 64)
    private String loginId;

    @Column(nullable = false, length = 64)
    private String name;

    @Column(name = "birth_date", nullable = false)
    private LocalDate birthDate;

    @Column(nullable = false, length = 320)
    private String email;

    @Column(name = "phone_number", nullable = false, length = 13)
    private String phoneNumber;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    protected User() {}

    public User(String loginId, String name, LocalDate birthDate, String email,
                String phoneNumber, String rawPassword, PasswordEncoder encoder) {
        if (loginId == null || !LOGIN_ID.matcher(loginId).matches()) {
            throw new CoreException(ErrorType.BAD_REQUEST, "로그인 ID는 영문과 숫자만 허용합니다.");
        }
        if (name == null || name.isBlank()) {
            throw new CoreException(ErrorType.BAD_REQUEST, "이름은 비어있을 수 없습니다.");
        }
        if (birthDate == null) {
            throw new CoreException(ErrorType.BAD_REQUEST, "생년월일이 필요합니다.");
        }
        if (email == null || !EMAIL.matcher(email).matches()) {
            throw new CoreException(ErrorType.BAD_REQUEST, "이메일 형식이 올바르지 않습니다.");
        }
        if (phoneNumber == null || !PHONE.matcher(phoneNumber).matches()) {
            throw new CoreException(ErrorType.BAD_REQUEST, "휴대폰 번호는 010-XXXX-XXXX 형식이어야 합니다.");
        }
        PasswordPolicy.validate(rawPassword, birthDate);

        this.loginId = loginId;
        this.name = name;
        this.birthDate = birthDate;
        this.email = email;
        this.phoneNumber = phoneNumber;
        this.passwordHash = encoder.encode(rawPassword);
    }

    public boolean verifyPassword(String rawPassword, PasswordEncoder encoder) {
        return encoder.matches(rawPassword, this.passwordHash);
    }

    public void changePassword(String currentRaw, String newRaw, PasswordEncoder encoder) {
        if (!verifyPassword(currentRaw, encoder)) {
            throw new CoreException(ErrorType.UNAUTHORIZED, "현재 비밀번호가 일치하지 않습니다.");
        }
        if (currentRaw.equals(newRaw)) {
            throw new CoreException(ErrorType.BAD_REQUEST, "새 비밀번호는 현재 비밀번호와 달라야 합니다.");
        }
        PasswordPolicy.validate(newRaw, this.birthDate);
        this.passwordHash = encoder.encode(newRaw);
    }
}
