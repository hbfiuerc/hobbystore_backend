// package com.tungnx.hobbystore.service;

// import java.util.HashMap;
// import java.util.List;
// import java.util.Map;

// import org.springframework.beans.factory.annotation.Autowired;
// import org.springframework.beans.factory.annotation.Value;
// import org.springframework.http.HttpEntity;
// import org.springframework.http.HttpHeaders;
// import org.springframework.http.MediaType;
// import org.springframework.stereotype.Service;
// import org.springframework.web.client.RestTemplate;

// import com.tungnx.hobbystore.entity.Product;
// import com.tungnx.hobbystore.repository.ProductRepository;

// @Service
// public class ChatbotService {

//     @Value("${gemini.api.key}")
//     private String apiKey;

//     @Value("${gemini.api.url}")
//     private String apiUrl;

//     @Autowired
//     private ProductRepository productRepository;

//     public String getChatbotResponse(String userMessage) {
//         try {
//             List<Product> products = productRepository.findAll();
//             StringBuilder productInfo = new StringBuilder();
            
//             for (Product p : products) {
//                 String productName = "Sản phẩm chưa có tên";
//                 if (p.getTranslations() != null && !p.getTranslations().isEmpty()) {
//                     productName = p.getTranslations().stream()
//                             .filter(t -> "vi".equalsIgnoreCase(t.getId().getLanguageCode())) 
//                             .map(t -> t.getName())
//                             .findFirst()
//                             .orElse(p.getTranslations().get(0).getName());
//                 }

//                 String statusText = (p.getStatus() != null) ? p.getStatus().name() : "CHƯA_CẬP_NHẬT";

//                 productInfo.append("- ").append(productName)
//                            .append(" (Giá: ").append(p.getPriceVnd()).append(" VNĐ, ")
//                            .append("Trạng thái: ").append(statusText).append(")\n");
//             }

//             String systemContext = "Bạn là nhân viên tư vấn bán hàng dễ thương của cửa hàng mô hình JP Hobby Store. " +
//                     "Bạn chỉ tư vấn dựa trên danh sách sản phẩm sau đây của cửa hàng:\n" + productInfo.toString() +
//                     "\nNếu khách hỏi sản phẩm không có trong danh sách, hãy xin lỗi và gợi ý sản phẩm khác. " +
//                     "Hãy trả lời ngắn gọn, thân thiện, dùng emoji.\n\n" +
//                     "Khách hàng hỏi: " + userMessage;

//             RestTemplate restTemplate = new RestTemplate();
//             HttpHeaders headers = new HttpHeaders();
//             headers.setContentType(MediaType.APPLICATION_JSON);

//             Map<String, Object> textPart = new HashMap<>();
//             textPart.put("text", systemContext);

//             Map<String, Object> partsMap = new HashMap<>();
//             partsMap.put("parts", List.of(textPart));

//             Map<String, Object> requestBody = new HashMap<>();
//             requestBody.put("contents", List.of(partsMap));

//             HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);

//             String fullUrl = apiUrl + apiKey;
//             Map<String, Object> response = restTemplate.postForObject(fullUrl, request, Map.class);

//             List<Map<String, Object>> candidates = (List<Map<String, Object>>) response.get("candidates");
//             Map<String, Object> content = (Map<String, Object>) candidates.get(0).get("content");
//             List<Map<String, Object>> parts = (List<Map<String, Object>>) content.get("parts");
            
//             return parts.get(0).get("text").toString();

//         } catch (Exception e) {
//             System.err.println("Lỗi gọi Gemini API: " + e.getMessage());
//             return "Xin lỗi, hiện tại hệ thống AI của JP Hobby đang bận bảo trì một xíu. Bạn quay lại sau nhé! 🙇‍♀️";
//         }
//     }

//     public String generateBlogContent(String prompt) {
//         try {
//             String systemContext = "Bạn là một chuyên gia viết nội dung Content Marketing cho cửa hàng mô hình JP Hobby Store (Shuminatsu). " +
//                     "Hãy viết một bài Blog lôi cuốn, chuẩn SEO dựa trên chủ đề sau: " + prompt + "\n" +
//                     "YÊU CẦU BẮT BUỘC: Chỉ trả về nội dung bằng mã HTML thuần túy (sử dụng các thẻ <h2>, <h3>, <p>, <ul>, <li>, <strong>...). " +
//                     "Tuyệt đối không bọc kết quả trong thẻ markdown như ```html hay ```.";

//             RestTemplate restTemplate = new RestTemplate();
//             HttpHeaders headers = new HttpHeaders();
//             headers.setContentType(MediaType.APPLICATION_JSON);

//             Map<String, Object> textPart = new HashMap<>();
//             textPart.put("text", systemContext);

//             Map<String, Object> partsMap = new HashMap<>();
//             partsMap.put("parts", List.of(textPart));

//             Map<String, Object> requestBody = new HashMap<>();
//             requestBody.put("contents", List.of(partsMap));

//             HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);

//             String fullUrl = apiUrl + apiKey;
//             Map<String, Object> response = restTemplate.postForObject(fullUrl, request, Map.class);

//             List<Map<String, Object>> candidates = (List<Map<String, Object>>) response.get("candidates");
//             Map<String, Object> content = (Map<String, Object>) candidates.get(0).get("content");
//             List<Map<String, Object>> parts = (List<Map<String, Object>>) content.get("parts");
            
//             String aiContent = parts.get(0).get("text").toString();
            
//             aiContent = aiContent.replace("```html", "").replace("```", "").trim();
            
//             return aiContent;

//         } catch (Exception e) {
//             System.err.println("Lỗi gọi Gemini API (Viết Blog): " + e.getMessage());
//             return "<p>Lỗi kết nối AI. Vui lòng tự viết nội dung nhé!</p>";
//         }
//     }
// }



package com.tungnx.hobbystore.service;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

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
    //Biến lưu trữ toàn bộ sản phẩm trên RAM (Cache)
    private List<Product> cachedProducts;

    @jakarta.annotation.PostConstruct
    public void initProductCache() {
        System.out.println("Đang tải dữ liệu sản phẩm lên RAM cho AI...");
        cachedProducts = productRepository.findAllForAI(); 
        System.out.println("Tải hoàn tất " + cachedProducts.size() + " sản phẩm!");
    }

    @org.springframework.scheduling.annotation.Scheduled(fixedRate = 3600000) 
    public void refreshCache() {
        cachedProducts = productRepository.findAllForAI();
    }    

    private static final int TOP_K_RESULTS = 10;

    public String getChatbotResponse(String userMessage, List<Map<String, String>> history) {
        try {
            List<Product> allProducts = this.cachedProducts;
            int totalProducts = allProducts.size();

            List<Product> topKProducts = allProducts.stream()
                .sorted((p1, p2) -> Double.compare(
                    calculateCosineSimilarity(userMessage, getProductSearchString(p2)),
                    calculateCosineSimilarity(userMessage, getProductSearchString(p1))
                ))
                .limit(TOP_K_RESULTS) 
                .collect(Collectors.toList());

            StringBuilder productInfo = new StringBuilder();
            for (Product p : topKProducts) {
                String productName = getProductNameVi(p);
                String productDesc = getProductDescriptionVi(p); 
                String statusText = (p.getStatus() != null) ? p.getStatus().name() : "CHƯA_CẬP_NHẬT";

                productInfo.append("- Tên sản phẩm: ").append(productName).append("\n")
                           .append("  + Giá: ").append(p.getPriceVnd()).append(" VNĐ\n")
                           .append("  + Trạng thái: ").append(statusText).append("\n")
                           .append("  + Mô tả chi tiết: ").append(productDesc).append("\n\n");
            }

            StringBuilder historyText = new StringBuilder();
            if (history != null && !history.isEmpty()) {
                for (Map<String, String> msg : history) {
                    String role = "user".equals(msg.get("sender")) ? "Khách hàng" : "Bạn (Bot)";
                    historyText.append(role).append(": ").append(msg.get("text")).append("\n");
                }
            }

         
            String systemContext = "Bạn là nhân viên tư vấn bán hàng chuyên nghiệp của JP Hobby Store.\n" +
                "THÔNG TIN HỆ THỐNG:\n" +
                "- Tổng số sản phẩm hiện có trong toàn bộ cửa hàng: " + totalProducts + " sản phẩm.\n" +
                "- Danh sách chi tiết " + topKProducts.size() + " sản phẩm liên quan nhất: \n" + productInfo.toString() + "\n" +
                
                "\n--- QUY TẮC TƯ VẤN BẮT BUỘC ---\n" +
                "1. TUYỆT ĐỐI KHÔNG nói 'cửa hàng chỉ có 10 sản phẩm'. Nếu khách hỏi số lượng, hãy dùng con số " + totalProducts + ".\n" +
                "2. Nếu khách dùng đại từ 'nó', 'cái đó', 'sản phẩm cuối', hãy đối chiếu với LỊCH SỬ TRÒ CHUYỆN bên dưới để xác định khách đang nói về sản phẩm nào.\n" +
                "3. Khi khách hỏi về đặc điểm hoặc thông số, hãy đọc kỹ mục 'Mô tả chi tiết' trong danh sách phía trên để trả lời.\n" +
                "4. Luôn trả lời bằng tiếng Việt, thân thiện và dùng emoji phù hợp.\n\n" +

                "--- LỊCH SỬ TRÒ CHUYỆN ---\n" +
                (historyText.length() > 0 ? historyText.toString() : "(Chưa có hội thoại trước đó)\n") +
                "\n--- CÂU HỎI MỚI NHẤT ---\n" +
                "Khách hàng: " + userMessage + "\n" +
                "Bạn (Bot):";

            return callGeminiApi(systemContext);

        } catch (Exception e) {
            System.err.println("Lỗi gọi Gemini API (Chatbot): " + e.getMessage());
            return "Xin lỗi, hệ thống AI của JP Hobby đang bận bảo trì xíu. Bạn quay lại sau nhé! 🙇‍♀️";
        }
    }

    // TOÁN HỌC VECTOR 

    private String getProductSearchString(Product p) {
        String name = getProductNameVi(p);
        String category = (p.getCategory() != null) ? p.getCategory().getSlug() : "";
        String desc = getProductDescriptionVi(p);
        
        StringBuilder hiddenTags = new StringBuilder();
        
        if (Boolean.TRUE.equals(p.getIsPreorder())) {
            hiddenTags.append("sắp về đặt trước pre-order coming soon ");
        }
        
        if (p.getStatus() != null && p.getStatus().name().equals("IN_STOCK")) {
            hiddenTags.append("có sẵn còn hàng mua ngay ");
        }

        hiddenTags.append("mới new "); 

        return (name + " " + category + " " + p.getSku() + " " + hiddenTags.toString() + " " + desc).toLowerCase();
    }

    private String getProductNameVi(Product p) {
        if (p.getTranslations() != null && !p.getTranslations().isEmpty()) {
            return p.getTranslations().stream()
                    .filter(t -> "vi".equalsIgnoreCase(t.getId().getLanguageCode()))
                    .map(t -> t.getName())
                    .findFirst()
                    .orElse(p.getTranslations().get(0).getName());
        }
        return "Sản phẩm chưa có tên";
    }

    private double calculateCosineSimilarity(String text1, String text2) {
        Map<String, Integer> vector1 = getTermFrequency(text1.toLowerCase());
        Map<String, Integer> vector2 = getTermFrequency(text2.toLowerCase());

        Set<String> uniqueTerms = new HashSet<>();
        uniqueTerms.addAll(vector1.keySet());
        uniqueTerms.addAll(vector2.keySet());

        double dotProduct = 0.0;
        double norm1 = 0.0;
        double norm2 = 0.0;

        for (String term : uniqueTerms) {
            int v1 = vector1.getOrDefault(term, 0);
            int v2 = vector2.getOrDefault(term, 0);
            dotProduct += v1 * v2;
            norm1 += Math.pow(v1, 2);
            norm2 += Math.pow(v2, 2);
        }

        if (norm1 == 0 || norm2 == 0) return 0.0;
        return dotProduct / (Math.sqrt(norm1) * Math.sqrt(norm2));
    }

    private Map<String, Integer> getTermFrequency(String text) {
        Map<String, Integer> tf = new HashMap<>();
        String[] words = text.split("\\s+");
        for (String word : words) {
            word = word.replaceAll("[^\\p{L}\\p{N}]", "");
            if (!word.isEmpty()) {
                tf.put(word, tf.getOrDefault(word, 0) + 1);
            }
        }
        return tf;
    }

    private String callGeminiApi(String systemContext) throws Exception {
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

        String fullUrl = apiUrl + apiKey;
        Map<String, Object> response = restTemplate.postForObject(fullUrl, request, Map.class);

        List<Map<String, Object>> candidates = (List<Map<String, Object>>) response.get("candidates");
        Map<String, Object> content = (Map<String, Object>) candidates.get(0).get("content");
        List<Map<String, Object>> parts = (List<Map<String, Object>>) content.get("parts");

        return parts.get(0).get("text").toString();
    }

    public String generateBlogContent(String prompt) {
        try {
            String systemContext = "Bạn là một chuyên gia Content Marketing cho JP Hobby Store. " +
                    "Hãy viết bài Blog lôi cuốn, chuẩn SEO cho chủ đề sau: " + prompt + "\n\n" +
                    "--- YÊU CẦU TỐI THƯỢNG (TUYỆT ĐỐI TUÂN THỦ) ---\n" +
                    "1. KHÔNG được mở bài bằng các câu giao tiếp, chào hỏi, hay nhận vai (Ví dụ: KHÔNG dùng 'Tuyệt vời!', 'Chào bạn', 'Với vai trò là...').\n" +
                    "2. Bắt đầu ngay lập tức vào nội dung bài viết.\n" +
                    "3. Chỉ trả về nội dung bằng HTML thuần túy (sử dụng <h2>, <h3>, <p>, <ul>, <li>...). Không dùng thẻ markdown như ```html.";
            String aiContent = callGeminiApi(systemContext);
            return aiContent.replace("```html", "").replace("```", "").trim();
        } catch (Exception e) {
            System.err.println("Lỗi gọi Gemini API (Viết Blog): " + e.getMessage());
            return "<p>Lỗi kết nối AI. Vui lòng tự viết nội dung nhé!</p>";
        }
    }

    private String getProductDescriptionVi(Product p) {
        if (p.getTranslations() != null && !p.getTranslations().isEmpty()) {
            String desc = p.getTranslations().stream()
                    .filter(t -> "vi".equalsIgnoreCase(t.getId().getLanguageCode()))
                    .map(t -> t.getDescription())
                    .findFirst()
                    .orElse(p.getTranslations().get(0).getDescription());
            
            if (desc != null && !desc.isBlank()) {
                desc = desc.replaceAll("<[^>]*>", " ").trim();
                return desc.length() > 3000 ? desc.substring(0, 3000) + "..." : desc;
            }
        }
        return "Chưa có thông tin mô tả chi tiết.";
    }
}
