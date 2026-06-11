package com.stay.domain.rate;

import com.stay.domain.shared.DateRange;
import com.stay.domain.shared.Money;
import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 숙박 기간 요금 합산 도메인 서비스 — 무상태, rate 도메인 객체들의 협력만 다룬다.
 * 총액 = Σ 각 숙박일 요금 (BR-4). 요금 누락 일자가 있으면 판매 불가 (BR-6).
 */
@Component
public class StayPriceCalculator {

    public Money calculateTotal(DateRange period, List<DailyRoomRate> rates) {
        Map<LocalDate, Money> priceByDate = toPriceMap(rates);
        Money total = Money.ZERO;
        for (LocalDate stayDate : period.stayDates()) {
            Money price = priceByDate.get(stayDate);
            if (price == null) {
                throw new CoreException(ErrorType.NOT_FOUND, "요금이 설정되지 않은 날짜가 있습니다: " + stayDate);
            }
            total = total.plus(price);
        }
        return total;
    }

    /** 기간 내 모든 숙박일의 요금이 존재하는지 — 예외 없이 판단 (상세 조회의 available 플래그용). */
    public boolean covers(DateRange period, List<DailyRoomRate> rates) {
        Map<LocalDate, Money> priceByDate = toPriceMap(rates);
        return period.stayDates().stream().allMatch(priceByDate::containsKey);
    }

    private Map<LocalDate, Money> toPriceMap(List<DailyRoomRate> rates) {
        return rates.stream()
            .collect(Collectors.toMap(DailyRoomRate::getStayDate, DailyRoomRate::getPrice, (first, dup) -> first));
    }
}
