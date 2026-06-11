package com.stay.domain.wishlist;

import com.stay.domain.BaseEntity;
import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;

/**
 * 찜 — 회원과 숙소 사이의 관계. (memberId, propertyId) 쌍은 유일하다 (BR-5).
 */
@Entity
@Table(
    name = "wishlist",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_wishlist_member_property", columnNames = {"member_id", "property_id"})
)
@Getter
public class Wishlist extends BaseEntity {

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "property_id", nullable = false)
    private Long propertyId;

    protected Wishlist() {}

    public Wishlist(Long memberId, Long propertyId) {
        if (memberId == null) {
            throw new CoreException(ErrorType.BAD_REQUEST, "회원 ID가 필요합니다.");
        }
        if (propertyId == null) {
            throw new CoreException(ErrorType.BAD_REQUEST, "숙소 ID가 필요합니다.");
        }

        this.memberId = memberId;
        this.propertyId = propertyId;
    }
}
