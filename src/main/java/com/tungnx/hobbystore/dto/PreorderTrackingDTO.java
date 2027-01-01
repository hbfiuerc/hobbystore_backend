package com.tungnx.hobbystore.dto;

import java.time.LocalDate;

import com.tungnx.hobbystore.entity.PreorderBatch;

public record PreorderTrackingDTO(Long id, String code, LocalDate expectedOn, LocalDate arrivedOn) {
    public static PreorderTrackingDTO from(PreorderBatch batch) {
        return new PreorderTrackingDTO(batch.getId(), batch.getCode(), batch.getExpectedOn(), batch.getArrivedOn());
    }
}
