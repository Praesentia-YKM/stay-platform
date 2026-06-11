package com.stay.infrastructure.inventory;

import com.stay.domain.inventory.DailyRoomInventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface DailyRoomInventoryJpaRepository extends JpaRepository<DailyRoomInventory, Long> {

    @Query("""
        select i from DailyRoomInventory i
        where i.roomTypeId = :roomTypeId
          and i.stayDate >= :checkIn and i.stayDate < :checkOut
          and i.deletedAt is null
        order by i.stayDate asc
        """)
    List<DailyRoomInventory> findForStay(@Param("roomTypeId") Long roomTypeId,
                                         @Param("checkIn") LocalDate checkIn,
                                         @Param("checkOut") LocalDate checkOut);
}
