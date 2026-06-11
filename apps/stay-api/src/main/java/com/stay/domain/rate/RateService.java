package com.stay.domain.rate;

import com.stay.domain.shared.DateRange;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@RequiredArgsConstructor
@Component
public class RateService {

    private final DailyRoomRateRepository rateRepository;

    @Transactional(readOnly = true)
    public List<DailyRoomRate> getRatesForStay(Long roomTypeId, DateRange period) {
        return rateRepository.findForStay(roomTypeId, period);
    }
}
