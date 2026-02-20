package com.tungnx.hobbystore.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import lombok.Data;

@Data
public class OrderDetailDTO {
    private Long id;
    private LocalDateTime createdAt;
    private String status;
    
    // Thông tin người nhận
    private String recipientName;
    private String recipientPhone;
    private String shippingAddress;
    
    // Thông tin thanh toán
    private String paymentMethod;
    private BigDecimal totalAmount;   // Tổng tiền hàng
    private BigDecimal shippingFee;   // Phí ship
    private BigDecimal finalAmount;   // Tổng thanh toán
    
    // Danh sách sản phẩm
    private List<OrderItemDetailDTO> items;

    @Data
    public static class OrderItemDetailDTO {
        private Long productId;
        private String productName;       // Lấy từ Snapshot
        private String productImage;      // Có thể query thêm để lấy ảnh
        private Integer quantity;
        private BigDecimal price;         // Giá lúc mua
        private BigDecimal subTotal;      // quantity * price
    }
}