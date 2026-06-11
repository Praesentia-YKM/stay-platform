package com.stay.infrastructure.rate;

import com.stay.domain.rate.DailyRoomRate;
import com.stay.domain.rate.DailyRoomRateRepository;
import com.stay.domain.shared.DateRange;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@RequiredArgsConstructor
@Component
public class DailyRoomRateRepositoryImpl implements DailyRoomRateRepository {

    private final DailyRoomRateJpaRepository rateJpaRepository;

    @Override
    public DailyRoomRate save(DailyRoomRate rate) {
        return rateJpaRepository.save(rate);
    }

    @Override
    public List<DailyRoomRate> findForStay(Long roomTypeId, DateRange period) {
        return rateJpaRepository.findForStay(roomTypeId, period.checkIn(), period.checkOut());
    }
}
