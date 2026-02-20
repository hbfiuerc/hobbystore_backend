package com.tungnx.hobbystore.dto;

import lombok.Data;

@Data
public class UserProfileDTO {
    private String fullName;
    private String phone;
    private String address;
    private String avatarUrl; // Nếu có upload ảnh avatar
    private String email; // Thường chỉ cho xem, không cho sửa
}