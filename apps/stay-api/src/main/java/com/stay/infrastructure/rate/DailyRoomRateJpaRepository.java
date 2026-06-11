package com.stay.infrastructure.rate;

import com.stay.domain.rate.DailyRoomRate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface DailyRoomRateJpaRepository extends JpaRepository<DailyRoomRate, Long> {

    @Query("""
        select r from DailyRoomRate r
        where r.roomTypeId = :roomTypeId
          and r.stayDate >= :checkIn and r.stayDate < :checkOut
          and r.deletedAt is null
        order by r.stayDate asc
        """)
    List<DailyRoomRate> findForStay(@Param("roomTypeId") Long roomTypeId,
                                    @Param("checkIn") LocalDate checkIn,
                                    @Param("checkOut") LocalDate checkOut);
}
