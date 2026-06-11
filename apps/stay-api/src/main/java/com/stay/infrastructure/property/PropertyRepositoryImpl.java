package com.stay.infrastructure.property;

import com.querydsl.core.BooleanBuilder;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.stay.domain.property.Property;
import com.stay.domain.property.PropertyRepository;
import com.stay.domain.property.PropertySortType;
import com.stay.domain.property.PropertyStatus;
import com.stay.domain.property.QProperty;
import com.stay.domain.roomtype.QRoomType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@RequiredArgsConstructor
@Component
public class PropertyRepositoryImpl implements PropertyRepository {

    private final PropertyJpaRepository propertyJpaRepository;
    private final JPAQueryFactory queryFactory;

    @Override
    public Property save(Property property) {
        return propertyJpaRepository.save(property);
    }

    @Override
    public Optional<Property> findById(Long id) {
        return propertyJpaRepository.findById(id);
    }

    @Override
    public List<Property> search(String region, PropertySortType sortType) {
        QProperty property = QProperty.property;

        BooleanBuilder where = new BooleanBuilder();
        where.and(property.status.eq(PropertyStatus.OPEN));
        where.and(property.deletedAt.isNull());
        if (region != null && !region.isBlank()) {
            where.and(property.location.region.eq(region));
        }

        if (sortType == PropertySortType.PRICE_ASC) {
            return searchByLowestPrice(property, where);
        }

        JPAQuery<Property> query = queryFactory.selectFrom(property).where(where);
        return switch (sortType) {
            case RECOMMENDED -> query
                .orderBy(property.rating.desc(), property.wishCount.desc(), property.id.asc())
                .fetch();
            case RATING_DESC -> query
                .orderBy(property.rating.desc(), property.id.asc())
                .fetch();
            case WISHES_DESC -> query
                .orderBy(property.wishCount.desc(), property.id.asc())
                .fetch();
            case PRICE_ASC -> throw new IllegalStateException("unreachable");
        };
    }

    /** 객실타입 최저 basePrice 오름차순 — id 목록을 집계 정렬로 뽑은 뒤 순서를 보존해 재조회한다. */
    private List<Property> searchByLowestPrice(QProperty property, BooleanBuilder where) {
        QRoomType roomType = QRoomType.roomType;

        List<Long> orderedIds = queryFactory.select(property.id)
            .from(property)
            .leftJoin(roomType).on(roomType.propertyId.eq(property.id), roomType.deletedAt.isNull())
            .where(where)
            .groupBy(property.id)
            .orderBy(roomType.basePrice.amount.min().asc(), property.id.asc())
            .fetch();

        Map<Long, Property> byId = propertyJpaRepository.findAllById(orderedIds).stream()
            .collect(Collectors.toMap(Property::getId, Function.identity()));
        return orderedIds.stream()
            .map(byId::get)
            .filter(Objects::nonNull)
            .toList();
    }
}
