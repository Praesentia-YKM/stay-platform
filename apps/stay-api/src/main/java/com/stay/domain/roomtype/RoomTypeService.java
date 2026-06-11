package com.stay.domain.roomtype;

import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@RequiredArgsConstructor
@Component
public class RoomTypeService {

    private final RoomTypeRepository roomTypeRepository;

    @Transactional(readOnly = true)
    public RoomType getRoomType(Long roomTypeId) {
        return roomTypeRepository.findById(roomTypeId)
            .orElseThrow(() -> new CoreException(ErrorType.NOT_FOUND, "존재하지 않는 객실타입입니다."));
    }

    @Transactional(readOnly = true)
    public List<RoomType> getRoomTypes(Long propertyId) {
        return roomTypeRepository.findAllByPropertyId(propertyId);
    }
}
