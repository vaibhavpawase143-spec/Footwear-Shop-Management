package com.footwear.saas.modules.catalog.repository;

import com.footwear.saas.modules.catalog.entity.FootwearSize;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FootwearSizeRepository extends JpaRepository<FootwearSize, Long> {

    List<FootwearSize> findAllBySystemIdOrderBySortOrderAsc(Long systemId);

    List<FootwearSize> findAllBySystemCodeIgnoreCaseOrderBySortOrderAsc(String systemCode);

    List<FootwearSize> findAllBySystemCodeIgnoreCaseAndGenderOrderBySortOrderAsc(String systemCode, String gender);

    Optional<FootwearSize> findBySystemIdAndSizeValueIgnoreCase(Long systemId, String sizeValue);

    Optional<FootwearSize> findBySystemCodeIgnoreCaseAndSizeValueIgnoreCase(String systemCode, String sizeValue);
}

