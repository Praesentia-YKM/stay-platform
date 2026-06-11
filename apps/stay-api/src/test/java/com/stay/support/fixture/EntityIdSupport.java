package com.stay.support.fixture;

import com.stay.domain.BaseEntity;

import java.lang.reflect.Field;

/**
 * 단위 테스트에서 영속 전 엔티티에 id를 부여하는 헬퍼.
 * Hibernate가 IDENTITY 채번 시 하는 일을 리플렉션으로 재현한다 (Fake Repository 전용).
 */
public final class EntityIdSupport {

    private EntityIdSupport() {}

    public static <T extends BaseEntity> T withId(T entity, Long id) {
        try {
            Field field = BaseEntity.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(entity, id);
            return entity;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("엔티티 id 부여 실패", e);
        }
    }
}
