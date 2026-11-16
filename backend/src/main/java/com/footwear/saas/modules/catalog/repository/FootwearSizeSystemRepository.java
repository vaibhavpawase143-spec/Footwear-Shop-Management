package com.footwear.saas.modules.catalog.repository;

import com.footwear.saas.modules.catalog.entity.FootwearSizeSystem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FootwearSizeSystemRepository extends JpaRepository<FootwearSizeSystem, Long> {

    Optional<FootwearSizeSystem> findByCodeIgnoreCase(String code);

    List<FootwearSizeSystem> findAllByOrderByIdAsc();
}

