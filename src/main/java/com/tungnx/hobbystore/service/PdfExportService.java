package com.tungnx.hobbystore.service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Service;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.tungnx.hobbystore.entity.Order;

@Service
public class PdfExportService {

    public byte[] generateOrderInvoicePdf(Order order) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 50, 50, 50, 50);
        PdfWriter.getInstance(document, baos);
        document.open();

        // 🌟 BÍ QUYẾT XỬ LÝ TIẾNG VIỆT: NẠP FONT ARIAL TỪ THƯ MỤC RESOURCES
        BaseFont bf;
        try {
            // Đường dẫn tới file font bạn vừa copy
            String fontPath = "src/main/resources/fonts/arial.ttf";
            // IDENTITY_H là chuẩn mã hóa hỗ trợ Unicode (Tiếng Việt)
            bf = BaseFont.createFont(fontPath, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
        } catch (Exception e) {
            System.err.println("Không tìm thấy file arial.ttf. Đang dùng font mặc định.");
            bf = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
        }

        // Tạo các kiểu chữ từ BaseFont Arial
        Font normalFont = new Font(bf, 12, Font.NORMAL, Color.BLACK);
        Font boldFont = new Font(bf, 12, Font.BOLD, Color.BLACK);
        Font titleFont = new Font(bf, 22, Font.BOLD, Color.BLACK);
        Font totalFont = new Font(bf, 16, Font.BOLD, Color.RED);

        // 1. Tiêu đề Hóa đơn
        Paragraph title = new Paragraph("HÓA ĐƠN BÁN HÀNG - JP HOBBY", titleFont);
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingAfter(20);
        document.add(title);

        // 2. Thông tin khách hàng
        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        String orderDate = order.getCreatedAt() != null ? order.getCreatedAt().format(dtf) : "N/A";

        document.add(new Paragraph("Mã đơn hàng: #" + order.getId(), boldFont));
        document.add(new Paragraph("Ngày đặt: " + orderDate, normalFont));
        document.add(new Paragraph("Khách hàng: " + order.getRecipientName(), normalFont));
        document.add(new Paragraph("Số điện thoại: " + order.getRecipientPhone(), normalFont));
        document.add(new Paragraph("Địa chỉ giao hàng: " + order.getShippingAddress(), normalFont));
        document.add(new Paragraph("Phương thức thanh toán: " + order.getPaymentMethod(), normalFont));
        document.add(new Paragraph(" ")); 

        // 3. Bảng Chi tiết Sản phẩm
        PdfPTable table = new PdfPTable(4);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{4f, 2f, 1.5f, 2.5f}); 

        String[] headers = {"Tên Sản Phẩm", "Đơn Giá", "SL", "Thành Tiền"};
        for (String header : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(header, boldFont));
            cell.setBackgroundColor(Color.LIGHT_GRAY);
            cell.setPadding(8);
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(cell);
        }

        DecimalFormat formatter = new DecimalFormat("###,###,### VND");
        
        order.getItems().forEach(item -> {
            // 🌟 KHẮC PHỤC LỖI TÊN SẢN PHẨM TRỐNG
            String pName = item.getProductNameSnapshot();
            if (pName == null || pName.trim().isEmpty()) {
                pName = "Sản phẩm ID: " + (item.getProduct() != null ? item.getProduct().getId() : "N/A");
            }

            PdfPCell nameCell = new PdfPCell(new Phrase(pName, normalFont));
            nameCell.setPadding(5);
            table.addCell(nameCell);

            // Đơn giá
            BigDecimal price = item.getPriceAtPurchase() != null ? item.getPriceAtPurchase() : BigDecimal.ZERO;
            PdfPCell priceCell = new PdfPCell(new Phrase(formatter.format(price), normalFont));
            priceCell.setPadding(5);
            priceCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            table.addCell(priceCell);

            // Số lượng
            int qty = item.getQuantity() != null ? item.getQuantity() : 0;
            PdfPCell qtyCell = new PdfPCell(new Phrase(String.valueOf(qty), normalFont));
            qtyCell.setPadding(5);
            qtyCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(qtyCell);

            // Thành tiền
            long itemTotal = price.longValue() * qty;
            PdfPCell totalCell = new PdfPCell(new Phrase(formatter.format(itemTotal), normalFont));
            totalCell.setPadding(5);
            totalCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            table.addCell(totalCell);
        });

        document.add(table);

        // 4. Tổng tiền cuối cùng
        Paragraph finalTotal = new Paragraph("TỔNG CỘNG: " + formatter.format(order.getFinalAmount()), totalFont);
        finalTotal.setAlignment(Element.ALIGN_RIGHT);
        finalTotal.setSpacingAfter(20);
        document.add(finalTotal);

        document.close();
        return baos.toByteArray();
    }
}