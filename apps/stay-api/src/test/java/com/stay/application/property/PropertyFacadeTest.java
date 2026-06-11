package com.stay.application.property;

import com.stay.domain.inventory.InventoryService;
import com.stay.domain.property.Amenity;
import com.stay.domain.property.Location;
import com.stay.domain.property.Property;
import com.stay.domain.property.PropertyService;
import com.stay.domain.property.PropertyType;
import com.stay.domain.rate.DailyRoomRate;
import com.stay.domain.rate.RateService;
import com.stay.domain.rate.StayPriceCalculator;
import com.stay.domain.roomtype.RoomType;
import com.stay.domain.roomtype.RoomTypeService;
import com.stay.domain.shared.DateRange;
import com.stay.domain.shared.Money;
import com.stay.support.fixture.EntityIdSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PropertyFacadeTest {

    private static final Long PROPERTY_ID = 100L;
    private static final Long ROOM_TYPE_ID = 10L;
    private static final LocalDate CHECK_IN = LocalDate.of(2026, 7, 1);
    private static final DateRange PERIOD = new DateRange(CHECK_IN, CHECK_IN.plusDays(2));

    @Mock PropertyService propertyService;
    @Mock RoomTypeService roomTypeService;
    @Mock InventoryService inventoryService;
    @Mock RateService rateService;

    private PropertyFacade facade;

    @BeforeEach
    void setUp() {
        facade = new PropertyFacade(propertyService, roomTypeService,
            inventoryService, rateService, new StayPriceCalculator());
    }

    private void stubProperty() {
        Property property = EntityIdSupport.withId(
            new Property("스테이호텔", PropertyType.HOTEL, new Location("서울", "주소"),
                "설명", Set.of(Amenity.WIFI)), PROPERTY_ID);
        when(propertyService.getProperty(PROPERTY_ID)).thenReturn(property);
    }

    private void stubRoomType(int maxCapacity) {
        RoomType roomType = EntityIdSupport.withId(
            new RoomType(PROPERTY_ID, "스탠다드", 2, maxCapacity, new Money(100_000)), ROOM_TYPE_ID);
        when(roomTypeService.getRoomTypes(PROPERTY_ID)).thenReturn(List.of(roomType));
    }

    private void stubRates(boolean full) {
        List<DailyRoomRate> rates = full
            ? List.of(new DailyRoomRate(ROOM_TYPE_ID, CHECK_IN, new Money(100_000)),
                      new DailyRoomRate(ROOM_TYPE_ID, CHECK_IN.plusDays(1), new Money(150_000)))
            : List.of(new DailyRoomRate(ROOM_TYPE_ID, CHECK_IN, new Money(100_000)));
        when(rateService.getRatesForStay(ROOM_TYPE_ID, PERIOD)).thenReturn(rates);
    }

    @DisplayName("상세 조회는 Property + RoomType + 재고 + 요금을 조합해 예약 가능 + 총액을 내려준다 (AC-1.1/1.2).")
    @Test
    void detailCombinesAvailabilityAndPrice() {
        stubProperty();
        stubRoomType(4);
        stubRates(true);
        when(inventoryService.isAvailable(ROOM_TYPE_ID, PERIOD)).thenReturn(true);

        PropertyInfo.Detail detail = facade.getPropertyDetail(PROPERTY_ID, PERIOD, 2);

        PropertyInfo.RoomTypeOffer offer = detail.roomTypes().get(0);
        assertThat(offer.available()).isTrue();
        assertThat(offer.totalPrice()).isEqualTo(250_000L);
        assertThat(offer.dailyRates()).hasSize(2);
    }

    @DisplayName("하루라도 매진이면 예약 불가로 표시한다 (AC-1.3) — 요금 정보는 그대로 제공.")
    @Test
    void markedUnavailable_whenInventorySoldOut() {
        stubProperty();
        stubRoomType(4);
        stubRates(true);
        when(inventoryService.isAvailable(ROOM_TYPE_ID, PERIOD)).thenReturn(false);

        PropertyInfo.RoomTypeOffer offer =
            facade.getPropertyDetail(PROPERTY_ID, PERIOD, 2).roomTypes().get(0);

        assertThat(offer.available()).isFalse();
        assertThat(offer.totalPrice()).isEqualTo(250_000L);
    }

    @DisplayName("요청 인원이 최대 인원을 초과하면 예약 불가로 표시한다.")
    @Test
    void markedUnavailable_whenCapacityExceeded() {
        stubProperty();
        stubRoomType(2);
        stubRates(true);
        when(inventoryService.isAvailable(ROOM_TYPE_ID, PERIOD)).thenReturn(true);

        PropertyInfo.RoomTypeOffer offer =
            facade.getPropertyDetail(PROPERTY_ID, PERIOD, 3).roomTypes().get(0);

        assertThat(offer.available()).isFalse();
    }

    @DisplayName("요금 미설정 일자가 있으면 예약 불가 + 총액 없음 (BR-6).")
    @Test
    void markedUnavailableWithoutPrice_whenRateMissing() {
        stubProperty();
        stubRoomType(4);
        stubRates(false);
        when(inventoryService.isAvailable(ROOM_TYPE_ID, PERIOD)).thenReturn(true);

        PropertyInfo.RoomTypeOffer offer =
            facade.getPropertyDetail(PROPERTY_ID, PERIOD, 2).roomTypes().get(0);

        assertThat(offer.available()).isFalse();
        assertThat(offer.totalPrice()).isNull();
    }
}
