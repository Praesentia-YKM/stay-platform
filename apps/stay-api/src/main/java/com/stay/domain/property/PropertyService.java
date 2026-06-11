package com.stay.domain.property;

import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@RequiredArgsConstructor
@Component
public class PropertyService {

    private final PropertyRepository propertyRepository;

    @Transactional(readOnly = true)
    public Property getProperty(Long propertyId) {
        return propertyRepository.findById(propertyId)
            .orElseThrow(() -> new CoreException(ErrorType.NOT_FOUND, "존재하지 않는 숙소입니다."));
    }

    @Transactional(readOnly = true)
    public List<Property> search(String region, PropertySortType sortType) {
        return propertyRepository.search(region, sortType);
    }

    @Transactional
    public void increaseWishCount(Long propertyId) {
        getProperty(propertyId).increaseWishCount();
    }

    @Transactional
    public void decreaseWishCount(Long propertyId) {
        getProperty(propertyId).decreaseWishCount();
    }
}
