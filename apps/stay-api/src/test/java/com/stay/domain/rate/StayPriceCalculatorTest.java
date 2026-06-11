package com.stay.domain.rate;

import com.stay.domain.shared.DateRange;
import com.stay.domain.shared.Money;
import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StayPriceCalculatorTest {

    private static final Long ROOM_TYPE_ID = 10L;
    private static final LocalDate CHECK_IN = LocalDate.of(2026, 7, 3); // 금요일
    /** 2박: 7/3(금), 7/4(토) */
    private static final DateRange PERIOD = new DateRange(CHECK_IN, CHECK_IN.plusDays(2));

    private final StayPriceCalculator calculator = new StayPriceCalculator();

    private DailyRoomRate rateOf(LocalDate stayDate, long price) {
        return new DailyRoomRate(ROOM_TYPE_ID, stayDate, new Money(price));
    }

    @DisplayName("총액 = 각 숙박일 요금의 합 — 주말 할증 같은 일자별 요금이 반영된다 (BR-4).")
    @Test
    void sumsDailyRates() {
        List<DailyRoomRate> rates = List.of(
            rateOf(CHECK_IN, 100_000),
            rateOf(CHECK_IN.plusDays(1), 150_000) // 토요일 할증
        );

        Money total = calculator.calculateTotal(PERIOD, rates);

        assertThat(total).isEqualTo(new Money(250_000));
    }

    @DisplayName("요금이 없는 숙박일이 있으면 NOT_FOUND — 판매 불가 (BR-6).")
    @Test
    void throwsNotFound_whenRateMissingForAnyDate() {
        List<DailyRoomRate> rates = List.of(rateOf(CHECK_IN, 100_000)); // 7/4 요금 없음

        CoreException e = assertThrows(CoreException.class,
            () -> calculator.calculateTotal(PERIOD, rates));
        assertThat(e.getErrorType()).isEqualTo(ErrorType.NOT_FOUND);
    }

    @DisplayName("covers는 모든 숙박일의 요금 존재 여부를 예외 없이 반환한다.")
    @Test
    void coversReturnsBoolean() {
        List<DailyRoomRate> full = List.of(
            rateOf(CHECK_IN, 100_000), rateOf(CHECK_IN.plusDays(1), 150_000));
        List<DailyRoomRate> partial = List.of(rateOf(CHECK_IN, 100_000));

        assertThat(calculator.covers(PERIOD, full)).isTrue();
        assertThat(calculator.covers(PERIOD, partial)).isFalse();
        assertThat(calculator.covers(PERIOD, List.of())).isFalse();
    }

    @DisplayName("체크아웃일의 요금은 합산에 포함되지 않는다 (반열림 BR-1).")
    @Test
    void checkOutDateRateIsIgnored() {
        List<DailyRoomRate> rates = List.of(
            rateOf(CHECK_IN, 100_000),
            rateOf(CHECK_IN.plusDays(1), 150_000),
            rateOf(CHECK_IN.plusDays(2), 999_999) // 체크아웃일 — 무시되어야 함
        );

        assertThat(calculator.calculateTotal(PERIOD, rates)).isEqualTo(new Money(250_000));
    }
}
