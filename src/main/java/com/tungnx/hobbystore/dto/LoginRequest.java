package com.tungnx.hobbystore.dto;

import lombok.Data;
import jakarta.validation.constraints.NotBlank;

@Data
public class LoginRequest {
    private String email;
    @NotBlank
    private String password;
    @NotBlank
    private String username;
}
