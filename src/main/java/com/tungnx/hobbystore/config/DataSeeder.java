package com.tungnx.hobbystore.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import com.tungnx.hobbystore.entity.Role;
import com.tungnx.hobbystore.repository.RoleRepository;

@Component
public class DataSeeder implements CommandLineRunner {

    @Autowired
    private RoleRepository roleRepository;

    @Override
    public void run(String... args) throws Exception {
        // Kiểm tra xem trong DB đã có ROLE_USER chưa, nếu chưa thì thêm mới
        if (roleRepository.findByName("ROLE_USER").isEmpty()) {
            Role userRole = new Role();
            userRole.setName("ROLE_USER");
            roleRepository.save(userRole);
        }

        // Tương tự với ROLE_ADMIN
        if (roleRepository.findByName("ROLE_ADMIN").isEmpty()) {
            Role adminRole = new Role();
            adminRole.setName("ROLE_ADMIN");
            roleRepository.save(adminRole);
        }
        
        // Tương tự với ROLE_VENDOR (nếu đồ án của bạn có người bán hàng)
        if (roleRepository.findByName("ROLE_VENDOR").isEmpty()) {
            Role vendorRole = new Role();
            vendorRole.setName("ROLE_VENDOR");
            roleRepository.save(vendorRole);
        }
    }
}
// Khi chạy ứng dụng lần đầu, bảng roles trong Database đang trống. 
// Nếu người dùng đăng ký ngay, hệ thống tìm ROLE_USER sẽ trả về null và gây lỗi