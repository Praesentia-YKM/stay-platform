package com.stay.infrastructure.inventory;

import com.stay.domain.inventory.DailyRoomInventory;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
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

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select i from DailyRoomInventory i
        where i.roomTypeId = :roomTypeId
          and i.stayDate >= :checkIn and i.stayDate < :checkOut
          and i.deletedAt is null
        order by i.stayDate asc
        """)
    List<DailyRoomInventory> findForStayWithLock(@Param("roomTypeId") Long roomTypeId,
                                                 @Param("checkIn") LocalDate checkIn,
                                                 @Param("checkOut") LocalDate checkOut);

    @Modifying(clearAutomatically = true)
    @Query("""
        update DailyRoomInventory i
        set i.availableCount = i.availableCount - 1
        where i.roomTypeId = :roomTypeId and i.stayDate = :stayDate
          and i.availableCount > 0 and i.deletedAt is null
        """)
    int tryDeduct(@Param("roomTypeId") Long roomTypeId, @Param("stayDate") LocalDate stayDate);

    @Modifying(clearAutomatically = true)
    @Query("""
        update DailyRoomInventory i
        set i.availableCount = i.availableCount + 1
        where i.roomTypeId = :roomTypeId and i.stayDate = :stayDate
          and i.availableCount < i.totalCount and i.deletedAt is null
        """)
    int tryRestock(@Param("roomTypeId") Long roomTypeId, @Param("stayDate") LocalDate stayDate);
}
