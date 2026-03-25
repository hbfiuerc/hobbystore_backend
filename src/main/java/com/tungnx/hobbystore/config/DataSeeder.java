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
        if (roleRepository.findByName("ROLE_USER").isEmpty()) {
            Role userRole = new Role();
            userRole.setName("ROLE_USER");
            roleRepository.save(userRole);
        }

        
        if (roleRepository.findByName("ROLE_ADMIN").isEmpty()) {
            Role adminRole = new Role();
            adminRole.setName("ROLE_ADMIN");
            roleRepository.save(adminRole);
        }
        
        if (roleRepository.findByName("ROLE_STAFF").isEmpty()) {
            Role staffRole = new Role();
            staffRole.setName("ROLE_STAFF");
            roleRepository.save(staffRole);
        }
    }
}
