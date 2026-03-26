package com.tungnx.hobbystore.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.repository.ProductRepository;

@Service
public class ChatbotService {

    @Value("${gemini.api.key}")
    private String apiKey;

    @Value("${gemini.api.url}")
    private String apiUrl;

    @Autowired
    private ProductRepository productRepository;

    public String getChatbotResponse(String userMessage) {
        try {
            // danh sách sản phẩm
            List<Product> products = productRepository.findAll();
            StringBuilder productInfo = new StringBuilder();
            
            for (Product p : products) {
                String productName = "Sản phẩm chưa có tên";
                if (p.getTranslations() != null && !p.getTranslations().isEmpty()) {
                    productName = p.getTranslations().get(0).getName(); 
                }
                
                String statusText = (p.getStatus() != null) ? p.getStatus().name() : "CHƯA_CẬP_NHẬT";

                productInfo.append("- ").append(productName)
                           .append(" (Giá: ").append(p.getPriceVnd()).append(" VNĐ, ")
                           .append("Trạng thái: ").append(statusText).append(")\n");
            }

            // Tạo Prompt 
            String systemContext = "Bạn là nhân viên tư vấn bán hàng dễ thương của cửa hàng mô hình JP Hobby Store. " +
                    "Bạn chỉ tư vấn dựa trên danh sách sản phẩm sau đây của cửa hàng:\n" + productInfo.toString() +
                    "\nNếu khách hỏi sản phẩm không có trong danh sách, hãy xin lỗi và gợi ý sản phẩm khác. " +
                    "Hãy trả lời ngắn gọn, thân thiện, dùng emoji.\n\n" +
                    "Khách hàng hỏi: " + userMessage;

            // Cấu hình payload gửi lên Google Gemini
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            // Xây dựng cục JSON theo chuẩn của Gemini API
            Map<String, Object> textPart = new HashMap<>();
            textPart.put("text", systemContext);

            Map<String, Object> partsMap = new HashMap<>();
            partsMap.put("parts", List.of(textPart));

            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("contents", List.of(partsMap));

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);

            // Gửi Request và lấy Response
            String fullUrl = apiUrl + apiKey;
            Map<String, Object> response = restTemplate.postForObject(fullUrl, request, Map.class);

            // Bóc tách câu trả lời từ cục JSON Google trả về
            List<Map<String, Object>> candidates = (List<Map<String, Object>>) response.get("candidates");
            Map<String, Object> content = (Map<String, Object>) candidates.get(0).get("content");
            List<Map<String, Object>> parts = (List<Map<String, Object>>) content.get("parts");
            
            return parts.get(0).get("text").toString();

        } catch (Exception e) {
            System.err.println("Lỗi gọi Gemini API: " + e.getMessage());
            return "Xin lỗi, hiện tại hệ thống AI của JP Hobby đang bận bảo trì một xíu. Bạn quay lại sau nhé! 🙇‍♀️";
        }
    }

    public String generateBlogContent(String prompt) {
        try {
            // 1. Tạo Prompt chuyên biệt cho việc viết Blog cho Shuminatsu
            String systemContext = "Bạn là một chuyên gia viết nội dung Content Marketing cho cửa hàng mô hình JP Hobby Store (Shuminatsu). " +
                    "Hãy viết một bài Blog lôi cuốn, chuẩn SEO dựa trên chủ đề sau: " + prompt + "\n" +
                    "YÊU CẦU BẮT BUỘC: Chỉ trả về nội dung bằng mã HTML thuần túy (sử dụng các thẻ <h2>, <h3>, <p>, <ul>, <li>, <strong>...). " +
                    "Tuyệt đối không bọc kết quả trong thẻ markdown như ```html hay ```.";

            // 2. Cấu hình payload y hệt hàm Chatbot của bạn
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            Map<String, Object> textPart = new HashMap<>();
            textPart.put("text", systemContext);

            Map<String, Object> partsMap = new HashMap<>();
            partsMap.put("parts", List.of(textPart));

            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("contents", List.of(partsMap));

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);

            // 3. Gửi Request lấy dữ liệu
            String fullUrl = apiUrl + apiKey;
            Map<String, Object> response = restTemplate.postForObject(fullUrl, request, Map.class);

            // 4. Bóc tách JSON
            List<Map<String, Object>> candidates = (List<Map<String, Object>>) response.get("candidates");
            Map<String, Object> content = (Map<String, Object>) candidates.get(0).get("content");
            List<Map<String, Object>> parts = (List<Map<String, Object>>) content.get("parts");
            
            String aiContent = parts.get(0).get("text").toString();
            
            // Đề phòng Gemini vẫn cố tình nhét chữ ```html vào đầu cuối
            aiContent = aiContent.replace("```html", "").replace("```", "").trim();
            
            return aiContent;

        } catch (Exception e) {
            System.err.println("Lỗi gọi Gemini API (Viết Blog): " + e.getMessage());
            return "<p>Lỗi kết nối AI. Vui lòng tự viết nội dung nhé!</p>";
        }
    }
}