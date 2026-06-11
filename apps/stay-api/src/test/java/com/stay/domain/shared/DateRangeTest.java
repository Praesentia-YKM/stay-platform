package com.stay.domain.shared;

import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DateRangeTest {

    private static final LocalDate CHECK_IN = LocalDate.of(2026, 7, 1);

    @DisplayName("체크인이 체크아웃보다 같거나 늦으면 BAD_REQUEST.")
    @ParameterizedTest(name = "checkOut = checkIn {0}일 후")
    @CsvSource({"0", "-1"})
    void throwsBadRequest_whenCheckInNotBeforeCheckOut(int offsetDays) {
        CoreException e = assertThrows(CoreException.class,
            () -> new DateRange(CHECK_IN, CHECK_IN.plusDays(offsetDays)));
        assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
    }

    @DisplayName("날짜가 null이면 BAD_REQUEST.")
    @Test
    void throwsBadRequest_whenNullDates() {
        assertThrows(CoreException.class, () -> new DateRange(null, CHECK_IN));
        assertThrows(CoreException.class, () -> new DateRange(CHECK_IN, null));
    }

    @DisplayName("2박 3일 — nights는 2, stayDates는 체크인일 포함·체크아웃일 제외 (반열림 BR-1).")
    @Test
    void stayDatesAreHalfOpen() {
        DateRange period = new DateRange(CHECK_IN, CHECK_IN.plusDays(2));

        assertThat(period.nights()).isEqualTo(2);
        assertThat(period.stayDates())
            .containsExactly(CHECK_IN, CHECK_IN.plusDays(1))
            .doesNotContain(CHECK_IN.plusDays(2));
    }

    @DisplayName("1박은 체크인일 하나만 점유한다.")
    @Test
    void oneNightOccupiesCheckInDateOnly() {
        DateRange period = new DateRange(CHECK_IN, CHECK_IN.plusDays(1));

        assertThat(period.nights()).isEqualTo(1);
        assertThat(period.stayDates()).containsExactly(CHECK_IN);
    }
}
