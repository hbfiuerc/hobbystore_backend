package com.tungnx.hobbystore.service;

import org.springframework.stereotype.Service;

import com.tungnx.hobbystore.ai.client.ChatModelClient;

@Service
public class BlogContentGenerationService {

    private final ChatModelClient chatModelClient;

    public BlogContentGenerationService(ChatModelClient chatModelClient) {
        this.chatModelClient = chatModelClient;
    }

    public String generate(String topic) {
        String prompt = """
                Bạn là chuyên gia Content Marketing cho JP Hobby Store.
                Viết bài blog chuẩn SEO về chủ đề: %s

                Yêu cầu:
                - Bắt đầu trực tiếp bằng nội dung, không chào hỏi hay tự giới thiệu.
                - Chỉ trả về HTML thuần với các thẻ h2, h3, p, ul, li, strong.
                - Không dùng markdown và không bọc kết quả trong ```html.
                - Không bịa thông số sản phẩm hoặc chính sách cửa hàng.
                """.formatted(topic);
        return chatModelClient.generate(prompt)
                .replace("```html", "")
                .replace("```", "")
                .trim();
    }
}
