package com.footwear.saas.modules.catalog.service;

import com.footwear.saas.modules.catalog.dto.FootwearSizeDto;
import com.footwear.saas.modules.catalog.dto.FootwearSizeSystemDto;
import com.footwear.saas.modules.catalog.dto.SizeConversionDto;
import com.footwear.saas.modules.catalog.entity.FootwearSize;
import com.footwear.saas.modules.catalog.entity.FootwearSizeSystem;
import com.footwear.saas.modules.catalog.entity.SizeConversion;
import com.footwear.saas.modules.catalog.repository.FootwearSizeRepository;
import com.footwear.saas.modules.catalog.repository.FootwearSizeSystemRepository;
import com.footwear.saas.modules.catalog.repository.SizeConversionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class FootwearSizeService {

    private final FootwearSizeSystemRepository sizeSystemRepository;
    private final FootwearSizeRepository sizeRepository;
    private final SizeConversionRepository sizeConversionRepository;

    public FootwearSizeService(
            FootwearSizeSystemRepository sizeSystemRepository,
            FootwearSizeRepository sizeRepository,
            SizeConversionRepository sizeConversionRepository
    ) {
        this.sizeSystemRepository = sizeSystemRepository;
        this.sizeRepository = sizeRepository;
        this.sizeConversionRepository = sizeConversionRepository;
    }

    public List<FootwearSizeSystemDto> listSizeSystems() {
        return sizeSystemRepository.findAllByOrderByIdAsc().stream()
                .map(this::mapSystemToDto)
                .toList();
    }

    public List<FootwearSizeDto> listSizesForSystem(String systemCode, String gender) {
        List<FootwearSize> sizes;
        if (StringUtils.hasText(gender)) {
            sizes = sizeRepository.findAllBySystemCodeIgnoreCaseAndGenderOrderBySortOrderAsc(systemCode, gender.trim().toUpperCase());
        } else {
            sizes = sizeRepository.findAllBySystemCodeIgnoreCaseOrderBySortOrderAsc(systemCode);
        }
        return sizes.stream().map(this::mapSizeToDto).toList();
    }

    public List<SizeConversionDto> getConversionsForSize(String fromSystemCode, String fromSizeValue) {
        if (StringUtils.hasText(fromSystemCode)) {
            if (sizeSystemRepository.findByCodeIgnoreCase(fromSystemCode.trim()).isEmpty()) {
                throw new IllegalArgumentException("Unsupported footwear size system: " + fromSystemCode);
            }
        }
        if (StringUtils.hasText(fromSystemCode) && StringUtils.hasText(fromSizeValue)) {
            if (sizeRepository.findBySystemCodeIgnoreCaseAndSizeValueIgnoreCase(fromSystemCode.trim(), fromSizeValue.trim()).isEmpty()) {
                throw new IllegalArgumentException("Invalid or unsupported size value '" + fromSizeValue + "' for system '" + fromSystemCode + "'");
            }
        }
        return sizeConversionRepository.findConversionsByFromSize(fromSystemCode, fromSizeValue).stream()
                .map(this::mapConversionToDto)
                .toList();
    }

    public List<SizeConversionDto> listAllConversions() {
        return sizeConversionRepository.findAllWithDetails().stream()
                .map(this::mapConversionToDto)
                .toList();
    }

    public FootwearSizeSystemDto mapSystemToDto(FootwearSizeSystem system) {
        List<FootwearSizeDto> sizes = sizeRepository.findAllBySystemIdOrderBySortOrderAsc(system.getId()).stream()
                .map(this::mapSizeToDto)
                .toList();

        return FootwearSizeSystemDto.builder()
                .id(system.getId())
                .code(system.getCode())
                .name(system.getName())
                .region(system.getRegion())
                .description(system.getDescription())
                .sizes(sizes)
                .build();
    }

    public FootwearSizeDto mapSizeToDto(FootwearSize size) {
        return FootwearSizeDto.builder()
                .id(size.getId())
                .systemId(size.getSystem().getId())
                .systemCode(size.getSystem().getCode())
                .sizeValue(size.getSizeValue())
                .sortOrder(size.getSortOrder())
                .gender(size.getGender())
                .build();
    }

    public SizeConversionDto mapConversionToDto(SizeConversion conversion) {
        return SizeConversionDto.builder()
                .id(conversion.getId())
                .fromSizeId(conversion.getFromSize().getId())
                .fromSystemCode(conversion.getFromSize().getSystem().getCode())
                .fromSizeValue(conversion.getFromSize().getSizeValue())
                .toSizeId(conversion.getToSize().getId())
                .toSystemCode(conversion.getToSize().getSystem().getCode())
                .toSizeValue(conversion.getToSize().getSizeValue())
                .notes(conversion.getNotes())
                .build();
    }
}

