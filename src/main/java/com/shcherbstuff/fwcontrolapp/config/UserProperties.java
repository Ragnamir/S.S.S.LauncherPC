package com.shcherbstuff.fwcontrolapp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "app.users")
public class UserProperties {
    private List<UserConfig> defaultUsers = new ArrayList<>();

    public List<UserConfig> getDefaultUsers() {
        return defaultUsers;
    }

    public void setDefaultUsers(List<UserConfig> defaultUsers) {
        this.defaultUsers = defaultUsers;
    }

    public static class UserConfig {
        private String username;
        private String password;
        private String role;

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        public String getRole() {
            return role;
        }

        public void setRole(String role) {
            this.role = role;
        }
    }
}

