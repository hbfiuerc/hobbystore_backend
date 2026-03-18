package com.tungnx.hobbystore.entity;
import java.io.Serializable;

import lombok.Data;

@Data
public class WishlistId implements Serializable {
    private Long userId;
    private Long productId;
}