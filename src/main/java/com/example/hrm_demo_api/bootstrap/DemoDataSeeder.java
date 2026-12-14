package com.example.hrm_demo_api.bootstrap;

import com.example.hrm_demo_api.entity.Role;
import com.example.hrm_demo_api.entity.User;
import com.example.hrm_demo_api.repository.RoleRepository;
import com.example.hrm_demo_api.repository.UserRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("demo")
public class DemoDataSeeder implements ApplicationRunner {
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;

    public DemoDataSeeder(UserRepository userRepository
    ,RoleRepository roleRepository
    ,PasswordEncoder passwordEncoder
    ,Environment environment){
        this.userRepository=userRepository;
        this.roleRepository=roleRepository;
        this.passwordEncoder=passwordEncoder;
        this.environment=environment;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        seedUser("hr_admin","surashel891@gmail.com", "HR_ADMIN", "HRM_ADMIN_PASSWORD");
        seedUser("demo_employee","shihab.uddin.aiub@gmail.com", "EMPLOYEE", "HRM_EMPLOYEE_PASSWORD");
    }
    private void seedUser(String username,String email, String roleCode, String passwordVariable) {
        if (userRepository.existsByUsername(username)) {
            return;
        }

        Role role = roleRepository.findByCodeAndActiveTrue(roleCode)
                .orElseThrow(() -> new IllegalStateException("Active role missing: " + roleCode));

        String password = environment.getRequiredProperty(passwordVariable);
        if (password.isBlank()) {
            throw new IllegalStateException(passwordVariable + " must not be blank");
        }

        User user = new User(username,email, passwordEncoder.encode(password), null);
        user.assignRole(role);
        userRepository.save(user);
    }
}
