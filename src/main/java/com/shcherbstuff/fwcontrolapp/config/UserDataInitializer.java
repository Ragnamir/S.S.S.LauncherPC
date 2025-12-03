package com.shcherbstuff.fwcontrolapp.config;

import com.shcherbstuff.fwcontrolapp.domain.User;
import com.shcherbstuff.fwcontrolapp.domain.UserRole;
import com.shcherbstuff.fwcontrolapp.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class UserDataInitializer implements CommandLineRunner {
    private static final Logger logger = LoggerFactory.getLogger(UserDataInitializer.class);
    
    private final UserRepository userRepository;
    private final UserProperties userProperties;
    private final PasswordEncoder passwordEncoder;

    public UserDataInitializer(UserRepository userRepository, UserProperties userProperties, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.userProperties = userProperties;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        logger.info("Инициализация пользователей из конфигурации...");
        
        for (UserProperties.UserConfig userConfig : userProperties.getDefaultUsers()) {
            if (userConfig.getUsername() == null || userConfig.getPassword() == null || userConfig.getRole() == null) {
                logger.warn("Пропущен пользователь с неполной конфигурацией: {}", userConfig);
                continue;
            }

            String username = userConfig.getUsername();
            UserRole role;
            try {
                role = UserRole.valueOf(userConfig.getRole().toUpperCase());
            } catch (IllegalArgumentException e) {
                logger.error("Неправильная роль пользователя '{}': {}", username, userConfig.getRole());
                continue;
            }

            if (userRepository.existsByUsername(username)) {
                logger.info("Пользователь '{}' уже существует, пропускаем", username);
                continue;
            }

            String passwordHash = passwordEncoder.encode(userConfig.getPassword());
            User user = new User(username, passwordHash, role);
            userRepository.save(user);
            logger.info("Создан пользователь: {} с ролью {}", username, role);
        }
        
        logger.info("Инициализация пользователей завершена");
    }
}

