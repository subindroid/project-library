package com.mercury.backend.member.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * [6.7] 사진 파일 저장·삭제. @TempDir = JUnit이 테스트마다 빈 임시 폴더를 만들고 끝나면 지워 줌
 * (진짜 uploads 폴더를 안 건드려요)
 */
class ProfileImageStorageTest {

    @TempDir
    Path tempDir;

    private ProfileImageStorage storage() {
        return new ProfileImageStorage(tempDir.toString());
    }

    @Test
    void 저장하면_profile_폴더에_파일이_생기고_주소를_돌려준다() throws Exception {
        ProfileImageStorage storage = storage();
        String url = storage.save(1024L, new byte[] { 1, 2, 3 });

        assertThat(url).matches("^/uploads/profile/1024_[0-9a-f]{16}\\.jpg$");
        Path file = tempDir.resolve("profile").resolve(url.substring("/uploads/profile/".length()));
        assertThat(Files.readAllBytes(file)).containsExactly(1, 2, 3);
    }

    @Test
    void 같은_회원이_두_번_올려도_이름이_다르다() {
        ProfileImageStorage storage = storage();
        assertThat(storage.save(7L, new byte[] { 1 })).isNotEqualTo(storage.save(7L, new byte[] { 1 }));
    }

    @Test
    void 지우면_파일이_없어진다() {
        ProfileImageStorage storage = storage();
        String url = storage.save(7L, new byte[] { 1 });
        Path file = storage.toFile(url);

        storage.deleteQuietly(url);
        assertThat(Files.exists(file)).isFalse();
        storage.deleteQuietly(url);   // 이미 없어도 오류 없음
    }

    @Test
    void 트랜잭션_밖에서는_deleteAfterCommit이_바로_지운다() {
        ProfileImageStorage storage = storage();
        String url = storage.save(7L, new byte[] { 1 });

        storage.deleteAfterCommit(url);
        assertThat(Files.exists(storage.toFile(url))).isFalse();
    }

    @Test
    void 우리_폴더_밖이나_카카오_주소는_건드리지_않는다() throws Exception {
        ProfileImageStorage storage = storage();
        Path outside = Files.writeString(tempDir.resolve("secret.txt"), "x");

        assertThat(storage.toFile("/uploads/profile/../secret.txt")).isNull();
        assertThat(storage.toFile("https://k.kakaocdn.net/p.jpg")).isNull();
        assertThat(storage.toFile(null)).isNull();
        storage.deleteQuietly("/uploads/profile/../secret.txt");
        assertThat(Files.exists(outside)).isTrue();
    }
}
