package com.shcherbstuff.fwcontrolapp.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf
                .ignoringRequestMatchers("/api/**") // Отключаем CSRF для API
            )
            .authorizeHttpRequests(auth -> auth
                // Публичный доступ
                .requestMatchers("/api/auth/**", "/login", "/login.html").permitAll()
                .requestMatchers("/css/**", "/js/**", "/assets/**", "/dist/**", "/vite.svg", "/src/**").permitAll()
                
                // Доступ по ролям для API
                .requestMatchers("/api/launchers/**").hasAnyRole("ENGINEER", "ARTIST", "PYROTECH")
                .requestMatchers("/api/programs/**").hasAnyRole("ARTIST", "PYROTECH")
                .requestMatchers("/api/execution/**").hasRole("PYROTECH")
                .requestMatchers("/api/telemetry/**").hasAnyRole("ARTIST", "PYROTECH")
                .requestMatchers("/api/logs/**").hasAnyRole("ARTIST", "PYROTECH")
                
                // Доступ к страницам по ролям
                .requestMatchers("/engineer", "/engineer/**").hasRole("ENGINEER")
                .requestMatchers("/artist", "/artist/**").hasRole("ARTIST")
                .requestMatchers("/pyrotech", "/pyrotech/**").hasRole("PYROTECH")
                
                // Главная страница - перенаправление на логин если не авторизован
                .requestMatchers("/", "/index.html").permitAll()
                
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/login.html")
                .loginProcessingUrl("/api/auth/login")
                .successHandler(customAuthenticationSuccessHandler())
                .failureUrl("/login.html?error=true")
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/api/auth/logout")
                .logoutSuccessUrl("/login.html?logout=true")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
                .permitAll()
            );

        return http.build();
    }

    @Bean
    public AuthenticationSuccessHandler customAuthenticationSuccessHandler() {
        return (HttpServletRequest request, HttpServletResponse response, 
                org.springframework.security.core.Authentication authentication) -> {
            String redirectUrl = "/";
            
            // Определяем URL редиректа в зависимости от роли
            for (GrantedAuthority authority : authentication.getAuthorities()) {
                String role = authority.getAuthority();
                if (role.equals("ROLE_ENGINEER")) {
                    redirectUrl = "/engineer";
                    break;
                } else if (role.equals("ROLE_ARTIST")) {
                    redirectUrl = "/artist";
                    break;
                } else if (role.equals("ROLE_PYROTECH")) {
                    redirectUrl = "/pyrotech";
                    break;
                }
            }
            
            response.sendRedirect(redirectUrl);
        };
    }
}

