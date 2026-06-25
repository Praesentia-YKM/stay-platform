package com.stay.application.reservation;

import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;

/**
 * 낙관적 락 충돌 시 reserve()를 트랜잭션 밖에서 재시도하는 진입점 (D3').
 * 차감+예약이 한 트랜잭션이라 충돌 시 둘 다 롤백되므로 보상 없이 reserve()를 다시 호출하면 된다.
 * 재시도 상한을 넘으면 CONFLICT로 종료한다 (BR-4).
 */
@RequiredArgsConstructor
@Component
public class ReserveRetryExecutor {

    private static final int MAX_ATTEMPTS = 3;

    private final ReservationFacade reservationFacade;

    public ReservationInfo reserveWithRetry(ReservationCommand.Reserve command) {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                return reservationFacade.reserve(command);
            } catch (OptimisticLockingFailureException e) {
                if (attempt == MAX_ATTEMPTS) {
                    throw new CoreException(ErrorType.CONFLICT, "예약이 동시에 몰려 처리에 실패했습니다. 다시 시도해주세요.");
                }
            }
        }
        throw new CoreException(ErrorType.INTERNAL_ERROR, "예약 재시도 흐름에 도달할 수 없는 상태입니다.");
    }
}
