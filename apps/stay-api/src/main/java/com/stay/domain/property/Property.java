package com.stay.domain.property;

import com.stay.domain.BaseEntity;
import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;

import java.util.HashSet;
import java.util.Set;

/**
 * 숙소. 위치·편의시설·평점·찜 수를 보유한다.
 * rating / wishCount 는 파생(비정규화) 필드 — 정렬·노출용이며 갱신 진입점만 제공한다.
 */
@Entity
@Table(name = "property")
@Getter
public class Property extends BaseEntity {

    private static final double MIN_RATING = 0.0;
    private static final double MAX_RATING = 5.0;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PropertyType type;

    @Embedded
    private Location location;

    @Column(length = 1000)
    private String description;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "property_amenity", joinColumns = @JoinColumn(name = "property_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "amenity", length = 30)
    private Set<Amenity> amenities = new HashSet<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PropertyStatus status;

    @Column(nullable = false)
    private double rating;

    @Column(name = "wish_count", nullable = false)
    private long wishCount;

    protected Property() {}

    public Property(String name, PropertyType type, Location location,
                    String description, Set<Amenity> amenities) {
        if (name == null || name.isBlank()) {
            throw new CoreException(ErrorType.BAD_REQUEST, "숙소명은 비어있을 수 없습니다.");
        }
        if (type == null) {
            throw new CoreException(ErrorType.BAD_REQUEST, "숙소 유형이 필요합니다.");
        }
        if (location == null) {
            throw new CoreException(ErrorType.BAD_REQUEST, "숙소 위치가 필요합니다.");
        }

        this.name = name;
        this.type = type;
        this.location = location;
        this.description = description;
        this.amenities = amenities == null ? new HashSet<>() : new HashSet<>(amenities);
        this.status = PropertyStatus.OPEN;
        this.rating = MIN_RATING;
        this.wishCount = 0;
    }

    public boolean isOpen() {
        return status == PropertyStatus.OPEN && getDeletedAt() == null;
    }

    public void increaseWishCount() {
        this.wishCount++;
    }

    /** 찜 수는 음수가 될 수 없다 (BR-7). 0에서의 감소는 카운터 정합 붕괴 신호다. */
    public void decreaseWishCount() {
        if (this.wishCount == 0) {
            throw new CoreException(ErrorType.CONFLICT, "찜 수는 음수가 될 수 없습니다.");
        }
        this.wishCount--;
    }

    /** 리뷰 집계가 평점을 반영하는 진입점. 리뷰 도메인은 본 라운드 범위 밖. */
    public void updateRating(double rating) {
        if (rating < MIN_RATING || rating > MAX_RATING) {
            throw new CoreException(ErrorType.BAD_REQUEST, "평점은 0.0 ~ 5.0 사이여야 합니다.");
        }
        this.rating = rating;
    }
}
