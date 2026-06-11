package com.stay.domain.shared;

import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.util.Objects;

/**
 * 금액 VO. 원(KRW) 단위 정수 금액만 다룬다. 불변.
 * (record가 아닌 클래스인 이유: QueryDSL APT가 record embeddable을 지원하지 않음)
 */
@Embeddable
public class Money {

    public static final Money ZERO = new Money(0);

    @Column(name = "amount", nullable = false)
    private long amount;

    protected Money() {}

    public Money(long amount) {
        if (amount < 0) {
            throw new CoreException(ErrorType.BAD_REQUEST, "금액은 음수일 수 없습니다.");
        }
        this.amount = amount;
    }

    public long amount() {
        return amount;
    }

    public Money plus(Money other) {
        return new Money(this.amount + other.amount);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Money other)) return false;
        return amount == other.amount;
    }

    @Override
    public int hashCode() {
        return Objects.hash(amount);
    }

    @Override
    public String toString() {
        return "Money[amount=" + amount + "]";
    }
}
