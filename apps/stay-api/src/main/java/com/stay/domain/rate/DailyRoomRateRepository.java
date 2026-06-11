package com.stay.domain.rate;

import com.stay.domain.shared.DateRange;

import java.util.List;

public interface DailyRoomRateRepository {
    DailyRoomRate save(DailyRoomRate rate);

    /** 기간 내 숙박일 요금 조회 (stayDate 오름차순). */
    List<DailyRoomRate> findForStay(Long roomTypeId, DateRange period);
}
