package com.stay.infrastructure.property;

import com.stay.domain.property.Property;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PropertyJpaRepository extends JpaRepository<Property, Long> {}
