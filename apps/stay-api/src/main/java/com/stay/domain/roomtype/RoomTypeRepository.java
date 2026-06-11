package com.stay.domain.roomtype;

import java.util.List;
import java.util.Optional;

public interface RoomTypeRepository {
    RoomType save(RoomType roomType);

    Optional<RoomType> findById(Long id);

    List<RoomType> findAllByPropertyId(Long propertyId);
}
