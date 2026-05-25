package com.stay.domain.user;

import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@RequiredArgsConstructor
@Component
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder encoder;

    @Transactional
    public User signup(String loginId, String name, LocalDate birthDate,
                       String email, String phoneNumber, String rawPassword) {
        if (userRepository.existsByLoginId(loginId)) {
            throw new CoreException(ErrorType.CONFLICT, "이미 사용 중인 로그인 ID 입니다.");
        }
        User user = new User(loginId, name, birthDate, email, phoneNumber, rawPassword, encoder);
        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public User authenticate(String loginId, String rawPassword) {
        User user = userRepository.findByLoginId(loginId)
            .orElseThrow(() -> new CoreException(ErrorType.UNAUTHORIZED, "인증에 실패했습니다."));
        if (!user.verifyPassword(rawPassword, encoder)) {
            throw new CoreException(ErrorType.UNAUTHORIZED, "인증에 실패했습니다.");
        }
        return user;
    }

    @Transactional
    public void changePassword(Long userId, String currentRaw, String newRaw) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new CoreException(ErrorType.NOT_FOUND));
        user.changePassword(currentRaw, newRaw, encoder);
    }
}
