package com.mercury.backend.global.config;

import java.nio.file.Path;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/*
 * [6.7] 저장한 프로필 사진을 주소로 보여 주기: GET /uploads/profile/1024_….jpg → 사진 폴더의 그 파일
 * (API v2 ME-04 "사진 주소를 어떻게 내보낼지는 배포 때" → 개발·배포 둘 다 스프링이 내보내는 방식 [제안])
 *   개발: 화면(5173) → Vite 프록시 '/uploads' → 8080
 *   배포: Nginx location /uploads/ → 8080 (가이드 ② 8장)
 * 폴더에 없는 파일이면 404 (GlobalExceptionHandler의 NoResourceFoundException → NOT_FOUND)
 */
@Configuration
public class UploadConfig implements WebMvcConfigurer {

    private final String uploadDir;

    public UploadConfig(@Value("${app.upload.dir:uploads}") String uploadDir) {
        this.uploadDir = uploadDir;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // "file:/절대/경로/uploads/" 처럼 file: + 끝에 / 가 있어야 폴더로 알아들어요
        String location = Path.of(uploadDir).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(location.endsWith("/") ? location : location + "/")
                .setCachePeriod(60 * 60 * 24 * 7);   // 브라우저가 7일 동안 다시 안 받아도 됨 (파일 이름이 매번 달라서 안전)
    }
}
