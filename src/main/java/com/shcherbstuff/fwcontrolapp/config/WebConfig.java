package com.shcherbstuff.fwcontrolapp.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Приоритет: сначала ищем в dist/ (production build), затем в static/ (dev)
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/dist/", "classpath:/static/")
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String resourcePath, Resource location) throws IOException {
                        Resource requestedResource = location.createRelative(resourcePath);
                        
                        // Если файл существует, возвращаем его
                        if (requestedResource.exists() && requestedResource.isReadable()) {
                            return requestedResource;
                        }
                        
                        // Для SPA: все маршруты возвращают index.html
                        if (resourcePath.startsWith("api/")) {
                            return null; // API запросы не обрабатываем здесь
                        }
                        
                        // Исключаем login.html из редиректа на index.html
                        if (resourcePath.equals("login.html") || resourcePath.startsWith("login.html")) {
                            return null; // Позволяем Spring Security обработать логин
                        }
                        
                        // Пробуем найти index.html для SPA маршрутов
                        Resource indexResource = location.createRelative("index.html");
                        if (indexResource.exists() && indexResource.isReadable()) {
                            return indexResource;
                        }
                        
                        return null;
                    }
                });
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        // Все маршруты фронтенда должны возвращать index.html для SPA
        registry.addViewController("/").setViewName("forward:/index.html");
        registry.addViewController("/engineer").setViewName("forward:/index.html");
        registry.addViewController("/artist").setViewName("forward:/index.html");
        registry.addViewController("/pyrotech").setViewName("forward:/index.html");
    }
}

