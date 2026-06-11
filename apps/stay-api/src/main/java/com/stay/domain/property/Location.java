package com.stay.domain.property;

import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.util.Objects;

/**
 * 숙소 위치 VO. region은 검색 키. 불변.
 * (record가 아닌 클래스인 이유: QueryDSL APT가 record embeddable을 지원하지 않음)
 */
@Embeddable
public class Location {

    @Column(name = "region", nullable = false, length = 50)
    private String region;

    @Column(name = "address", nullable = false, length = 200)
    private String address;

    protected Location() {}

    public Location(String region, String address) {
        if (region == null || region.isBlank()) {
            throw new CoreException(ErrorType.BAD_REQUEST, "지역은 비어있을 수 없습니다.");
        }
        if (address == null || address.isBlank()) {
            throw new CoreException(ErrorType.BAD_REQUEST, "주소는 비어있을 수 없습니다.");
        }
        this.region = region;
        this.address = address;
    }

    public String region() {
        return region;
    }

    public String address() {
        return address;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Location other)) return false;
        return Objects.equals(region, other.region) && Objects.equals(address, other.address);
    }

    @Override
    public int hashCode() {
        return Objects.hash(region, address);
    }
}
