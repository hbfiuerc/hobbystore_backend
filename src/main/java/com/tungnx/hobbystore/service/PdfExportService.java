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
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.lowagie.text.pdf.draw.LineSeparator;
import com.tungnx.hobbystore.entity.Order;

@Service
public class PdfExportService {

    public byte[] generateOrderInvoicePdf(Order order) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 50, 50, 50, 50);
        PdfWriter.getInstance(document, baos);
        document.open();

        BaseFont bf;
        try {
            String fontPath = "src/main/resources/fonts/arial.ttf";
            bf = BaseFont.createFont(fontPath, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
        } catch (Exception e) {
            System.err.println("Không tìm thấy file arial.ttf. Đang dùng font mặc định.");
            bf = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
        }

        // Tạo các kiểu chữ
        Font normalFont = new Font(bf, 12, Font.NORMAL, Color.BLACK);
        Font boldFont = new Font(bf, 12, Font.BOLD, Color.BLACK);
        Font titleFont = new Font(bf, 22, Font.BOLD, Color.RED);
        Font brandFont = new Font(bf, 14, Font.BOLD, Color.DARK_GRAY);
        Font smallItalicFont = new Font(bf, 10, Font.ITALIC, Color.GRAY);
        Font redBoldFont = new Font(bf, 14, Font.BOLD, Color.RED);
        Font greenBoldFont = new Font(bf, 12, Font.BOLD, new Color(0, 153, 51));

        DecimalFormat formatter = new DecimalFormat("###,###,### VND");

        // 🌟 1. HEADER: TÊN THƯƠNG HIỆU SHUMINATSU VÀ THÔNG TIN CHUNG
        PdfPTable headerTable = new PdfPTable(2);
        headerTable.setWidthPercentage(100);
        headerTable.setWidths(new float[]{1f, 1f});

        PdfPCell brandCell = new PdfPCell();
        brandCell.setBorder(Rectangle.NO_BORDER);
        brandCell.addElement(new Paragraph("SHUMINATSU", titleFont));
        brandCell.addElement(new Paragraph("Mô Hình & Đồ Chơi Nhật Bản", smallItalicFont));
        brandCell.addElement(new Paragraph("Hotline: 0988.917.360", normalFont));
        brandCell.addElement(new Paragraph("Website: shuminatsu.vn", normalFont));

        PdfPCell titleCell = new PdfPCell();
        titleCell.setBorder(Rectangle.NO_BORDER);
        titleCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        
        Paragraph invoiceTitle = new Paragraph("HÓA ĐƠN BÁN HÀNG", brandFont);
        invoiceTitle.setAlignment(Element.ALIGN_RIGHT);
        titleCell.addElement(invoiceTitle);
        
        Paragraph orderIdPara = new Paragraph("Mã đơn hàng: #" + order.getId(), boldFont);
        orderIdPara.setAlignment(Element.ALIGN_RIGHT);
        titleCell.addElement(orderIdPara);
        
        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        String orderDate = order.getCreatedAt() != null ? order.getCreatedAt().format(dtf) : "N/A";
        Paragraph datePara = new Paragraph("Ngày đặt: " + orderDate, normalFont);
        datePara.setAlignment(Element.ALIGN_RIGHT);
        titleCell.addElement(datePara);

        headerTable.addCell(brandCell);
        headerTable.addCell(titleCell);
        document.add(headerTable);
        
        document.add(new Paragraph(" "));
        document.add(new LineSeparator(1f, 100f, Color.LIGHT_GRAY, Element.ALIGN_CENTER, -5f));
        document.add(new Paragraph(" "));

        // 🌟 2. THÔNG TIN KHÁCH HÀNG
        document.add(new Paragraph("THÔNG TIN KHÁCH HÀNG", boldFont));
        document.add(new Paragraph("Người nhận: " + order.getRecipientName(), normalFont));
        document.add(new Paragraph("Số điện thoại: " + order.getRecipientPhone(), normalFont));
        document.add(new Paragraph("Địa chỉ giao hàng: " + order.getShippingAddress(), normalFont));
        document.add(new Paragraph("Phương thức thanh toán: " + order.getPaymentMethod(), normalFont));
        document.add(new Paragraph(" "));

        // 🌟 3. BẢNG DANH SÁCH SẢN PHẨM
        PdfPTable table = new PdfPTable(4);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{5f, 1.5f, 2.5f, 3f}); 

        String[] headers = {"Tên Sản Phẩm", "SL", "Đơn Giá", "Thành Tiền"};
        for (String header : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(header, boldFont));
            cell.setBackgroundColor(new Color(240, 240, 240));
            cell.setPadding(8);
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(cell);
        }

        order.getItems().forEach(item -> {
            String pName = item.getProductNameSnapshot();
            if (pName == null || pName.trim().isEmpty()) {
                pName = "Sản phẩm ID: " + (item.getProduct() != null ? item.getProduct().getId() : "N/A");
            }

            PdfPCell nameCell = new PdfPCell(new Phrase(pName, normalFont));
            nameCell.setPadding(6);
            table.addCell(nameCell);

            int qty = item.getQuantity() != null ? item.getQuantity() : 0;
            PdfPCell qtyCell = new PdfPCell(new Phrase(String.valueOf(qty), normalFont));
            qtyCell.setPadding(6);
            qtyCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(qtyCell);

            BigDecimal price = item.getPriceAtPurchase() != null ? item.getPriceAtPurchase() : BigDecimal.ZERO;
            PdfPCell priceCell = new PdfPCell(new Phrase(formatter.format(price), normalFont));
            priceCell.setPadding(6);
            priceCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            table.addCell(priceCell);

            long itemTotal = price.longValue() * qty;
            PdfPCell totalCell = new PdfPCell(new Phrase(formatter.format(itemTotal), normalFont));
            totalCell.setPadding(6);
            totalCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            table.addCell(totalCell);
        });
        document.add(table);

        // 🌟 4. KHU VỰC DÒNG TIỀN (PRE-ORDER LOGIC)
        PdfPTable summaryTable = new PdfPTable(2);
        summaryTable.setWidthPercentage(100);
        summaryTable.setWidths(new float[]{7f, 3f});
        summaryTable.setSpacingBefore(15f);

        addSummaryRow(summaryTable, "Tổng giá trị đơn hàng:", formatter.format(order.getFinalAmount()), normalFont, normalFont);
        addSummaryRow(summaryTable, "Phí vận chuyển:", "Miễn phí", normalFont, normalFont);

        BigDecimal paid = order.getPaidAmount() != null ? order.getPaidAmount() : BigDecimal.ZERO;
        BigDecimal finalAmount = order.getFinalAmount() != null ? order.getFinalAmount() : BigDecimal.ZERO;
        BigDecimal remaining = order.getRemainingAmount() != null ? order.getRemainingAmount() : finalAmount.subtract(paid);

        // Logic phân tích thanh toán
        if (paid.compareTo(finalAmount) >= 0) {
            addSummaryRow(summaryTable, "TÌNH TRẠNG:", "ĐÃ THANH TOÁN 100%", boldFont, greenBoldFont);
        } else if (paid.compareTo(BigDecimal.ZERO) > 0) {
            addSummaryRow(summaryTable, "Đã đặt cọc (Thanh toán trước):", "- " + formatter.format(paid), normalFont, normalFont);
            addSummaryRow(summaryTable, "SỐ TIỀN CẦN THU (COD):", formatter.format(remaining), redBoldFont, redBoldFont);
        } else {
            addSummaryRow(summaryTable, "SỐ TIỀN CẦN THU (COD):", formatter.format(finalAmount), redBoldFont, redBoldFont);
        }
        document.add(summaryTable);

        // 🌟 5. LỜI CẢM ƠN
        document.add(new Paragraph(" "));
        Paragraph thankYou = new Paragraph("Cảm ơn bạn đã tin tưởng và mua sắm tại Shuminatsu!", smallItalicFont);
        thankYou.setAlignment(Element.ALIGN_CENTER);
        document.add(thankYou);

        document.close();
        return baos.toByteArray();
    }

    // Hàm phụ trợ tạo dòng tổng kết
    private void addSummaryRow(PdfPTable table, String label, String value, Font labelFont, Font valueFont) {
        PdfPCell labelCell = new PdfPCell(new Phrase(label, labelFont));
        labelCell.setBorder(Rectangle.NO_BORDER);
        labelCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        labelCell.setPaddingTop(5f);

        PdfPCell valueCell = new PdfPCell(new Phrase(value, valueFont));
        valueCell.setBorder(Rectangle.NO_BORDER);
        valueCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        valueCell.setPaddingTop(5f);

        table.addCell(labelCell);
        table.addCell(valueCell);
    }
}