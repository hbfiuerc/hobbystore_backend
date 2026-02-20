package com.tungnx.hobbystore.dto;

import lombok.Data;

@Data
public class AddressDTO {
    private Long id;
    private String recipientName;
    private String phone;
    private String addressLine;
    private String city;
    private String district;
    private Boolean isDefault;
    
    // Helper method để hiển thị chuỗi địa chỉ đầy đủ (cho tiện)
    public String getFullAddress() {
        return String.format("%s, %s, %s", addressLine, district, city);
    }
}