package com.footwear.saas.modules.catalog.repository;

import com.footwear.saas.modules.catalog.entity.SizeConversion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SizeConversionRepository extends JpaRepository<SizeConversion, Long> {

    List<SizeConversion> findAllByFromSizeId(Long fromSizeId);

    @Query("""
                SELECT sc FROM SizeConversion sc
                JOIN FETCH sc.fromSize fs
                JOIN FETCH fs.system fss
                JOIN FETCH sc.toSize ts
                JOIN FETCH ts.system tss
                WHERE UPPER(fss.code) = UPPER(:fromSystemCode)
                  AND UPPER(fs.sizeValue) = UPPER(:fromSizeValue)
            """)
    List<SizeConversion> findConversionsByFromSize(
            @Param("fromSystemCode") String fromSystemCode,
            @Param("fromSizeValue") String fromSizeValue);

    @Query("""
                SELECT sc FROM SizeConversion sc
                JOIN FETCH sc.fromSize fs
                JOIN FETCH fs.system fss
                JOIN FETCH sc.toSize ts
                JOIN FETCH ts.system tss
                ORDER BY fss.code ASC, fs.sortOrder ASC
            """)
    List<SizeConversion> findAllWithDetails();
}
