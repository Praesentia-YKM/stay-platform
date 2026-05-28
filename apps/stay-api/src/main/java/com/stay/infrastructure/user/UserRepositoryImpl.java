package com.stay.infrastructure.user;

import com.stay.domain.user.User;
import com.stay.domain.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@RequiredArgsConstructor
@Component
public class UserRepositoryImpl implements UserRepository {
    private final UserJpaRepository jpa;

    @Override public User save(User user) { return jpa.save(user); }
    @Override public Optional<User> findById(Long id) { return jpa.findById(id); }
    @Override public Optional<User> findByLoginId(String loginId) { return jpa.findByLoginId(loginId); }
    @Override public boolean existsByLoginId(String loginId) { return jpa.existsByLoginId(loginId); }
}
