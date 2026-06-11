package com.stay.infrastructure.roomtype;

import com.stay.domain.roomtype.RoomType;
import com.stay.domain.roomtype.RoomTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@RequiredArgsConstructor
@Component
public class RoomTypeRepositoryImpl implements RoomTypeRepository {

    private final RoomTypeJpaRepository roomTypeJpaRepository;

    @Override
    public RoomType save(RoomType roomType) {
        return roomTypeJpaRepository.save(roomType);
    }

    @Override
    public Optional<RoomType> findById(Long id) {
        return roomTypeJpaRepository.findById(id);
    }

    @Override
    public List<RoomType> findAllByPropertyId(Long propertyId) {
        return roomTypeJpaRepository.findAllByPropertyIdOrderByIdAsc(propertyId);
    }
}
