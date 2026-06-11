package com.stay.domain.shared;

import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import jakarta.persistence.Embeddable;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

/**
 * 체크인~체크아웃 기간 VO. 반열림 구간 [checkIn, checkOut) — 체크아웃일은 숙박일이 아니다 (BR-1). 불변.
 * 과거 날짜 검증은 생성 시점 규칙이므로 여기 두지 않는다 (영속 재수화 시 과거 예약이 정상 존재).
 * (record가 아닌 클래스인 이유: QueryDSL APT가 record embeddable을 지원하지 않음)
 */
@Embeddable
public class DateRange {

    private LocalDate checkIn;
    private LocalDate checkOut;

    protected DateRange() {}

    public DateRange(LocalDate checkIn, LocalDate checkOut) {
        if (checkIn == null || checkOut == null) {
            throw new CoreException(ErrorType.BAD_REQUEST, "체크인/체크아웃 날짜가 필요합니다.");
        }
        if (!checkIn.isBefore(checkOut)) {
            throw new CoreException(ErrorType.BAD_REQUEST, "체크인 날짜는 체크아웃 날짜보다 앞서야 합니다.");
        }
        this.checkIn = checkIn;
        this.checkOut = checkOut;
    }

    public LocalDate checkIn() {
        return checkIn;
    }

    public LocalDate checkOut() {
        return checkOut;
    }

    /** 박 수 = 숙박일 개수 */
    public int nights() {
        return (int) ChronoUnit.DAYS.between(checkIn, checkOut);
    }

    /** 점유하는 숙박일 목록. 체크인일 포함, 체크아웃일 제외. */
    public List<LocalDate> stayDates() {
        return checkIn.datesUntil(checkOut).toList();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DateRange other)) return false;
        return Objects.equals(checkIn, other.checkIn) && Objects.equals(checkOut, other.checkOut);
    }

    @Override
    public int hashCode() {
        return Objects.hash(checkIn, checkOut);
    }

    @Override
    public String toString() {
        return "DateRange[" + checkIn + " ~ " + checkOut + ")";
    }
}
