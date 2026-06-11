package com.stay.domain.shared;

import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MoneyTest {

    @DisplayName("음수 금액은 생성할 수 없다.")
    @Test
    void throwsBadRequest_whenNegativeAmount() {
        CoreException e = assertThrows(CoreException.class, () -> new Money(-1));
        assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
    }

    @DisplayName("0원은 유효하며 ZERO 상수와 같다.")
    @Test
    void zeroIsValid() {
        assertThat(new Money(0)).isEqualTo(Money.ZERO);
    }

    @DisplayName("plus는 두 금액의 합인 새 Money를 반환한다 (불변).")
    @Test
    void plusReturnsSum() {
        Money base = new Money(100_000);

        Money result = base.plus(new Money(30_000));

        assertThat(result).isEqualTo(new Money(130_000));
        assertThat(base).isEqualTo(new Money(100_000));
    }
}
