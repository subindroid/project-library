package com.mercury.backend.member.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import lombok.extern.slf4j.Slf4j;

/*
 * [6.7] 프로필 사진 파일을 서버 폴더에 저장·삭제 (팀 결정 B2 11/9: KT 클라우드 서버에 저장)
 *
 * 폴더: app.upload.dir(.env UPLOAD_DIR, 기본 "uploads") 아래 profile/
 *   예) 저장 위치 uploads/profile/1024_8f3a9c01d2e4b5a6.jpg  → DB·응답 주소 /uploads/profile/1024_8f3a9c01d2e4b5a6.jpg
 * 파일 이름 = 회원 번호 + "_" + 무작위 16글자 → 남의 사진 주소를 짐작할 수 없어요 (ERD 4-1 제안)
 * 주소 /uploads/** 를 실제 파일로 이어 주는 건 global/config/UploadConfig
 */
@Slf4j
@Component
public class ProfileImageStorage {

    public static final String URL_PREFIX = "/uploads/profile/";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Path profileDir;   // 사진을 넣는 진짜 폴더 (절대 경로)

    public ProfileImageStorage(@Value("${app.upload.dir:uploads}") String uploadDir) {
        // toAbsolutePath: "uploads"처럼 상대 경로면 서버를 켠 폴더 기준으로 바꿈. normalize: "a/../b" → "b"
        this.profileDir = Path.of(uploadDir).toAbsolutePath().normalize().resolve("profile");
        log.info("프로필 사진 폴더: {}", profileDir);   // 서버 켤 때 어디에 저장되는지 로그로 보여 줌
    }

    /* 사진 저장 → 응답·DB에 넣을 주소 ("/uploads/profile/…jpg") */
    public String save(Long memberId, byte[] jpeg) {
        byte[] random = new byte[8];
        RANDOM.nextBytes(random);
        String fileName = memberId + "_" + HexFormat.of().formatHex(random) + ".jpg";   // 8바이트 → 16글자
        try {
            Files.createDirectories(profileDir);                 // 폴더가 없으면 만듦 (있으면 그대로)
            Files.write(profileDir.resolve(fileName), jpeg);
        } catch (IOException e) {
            throw new UncheckedIOException("프로필 사진 저장 실패: " + profileDir, e);   // 폴더 권한 등 → 500
        }
        return URL_PREFIX + fileName;
    }

    /*
     * 주소에 해당하는 파일 지우기. 실패해도 오류를 던지지 않고 로그만 (사진 하나 못 지워서 수정·탈퇴가 실패하면 안 돼서)
     * 우리 폴더 밖을 가리키는 주소("/uploads/profile/../../x")나 카카오 사진 주소는 건드리지 않음
     */
    public void deleteQuietly(String url) {
        Path file = toFile(url);
        if (file == null) {
            return;
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("프로필 사진 파일을 못 지움: {} ({})", file, e.getMessage());
        }
    }

    /*
     * DB 저장이 "확정된 뒤에" 지우기 (트랜잭션 안에서 부를 때)
     * 왜: 트랜잭션 중간에 파일을 먼저 지웠는데 그 뒤 DB 저장이 실패해서 되돌려지면, DB는 옛 주소인데 파일은 없어요
     *     → afterCommit(확정 뒤)에 지우면 그런 일이 없어요. 트랜잭션 밖이면 바로 지움
     */
    public void deleteAfterCommit(String url) {
        if (toFile(url) == null) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    deleteQuietly(url);
                }
            });
        } else {
            deleteQuietly(url);
        }
    }

    /* 우리 사진 주소면 진짜 파일 경로, 아니면 null */
    Path toFile(String url) {
        if (url == null || !url.startsWith(URL_PREFIX)) {
            return null;                                         // null, 카카오 사진 주소 등
        }
        Path file = profileDir.resolve(url.substring(URL_PREFIX.length())).normalize();
        // normalize 뒤에도 profileDir 안이어야 함 ("../"로 밖에 나가는 주소 막기)
        if (!file.getParent().equals(profileDir)) {
            return null;
        }
        return file;
    }

    Path profileDir() {
        return profileDir;
    }
}
