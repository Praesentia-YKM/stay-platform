package com.stay.infrastructure.roomtype;

import com.stay.domain.roomtype.RoomType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RoomTypeJpaRepository extends JpaRepository<RoomType, Long> {
    List<RoomType> findAllByPropertyIdOrderByIdAsc(Long propertyId);
}
