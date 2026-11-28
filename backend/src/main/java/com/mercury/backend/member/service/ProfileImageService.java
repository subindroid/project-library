package com.mercury.backend.member.service;

import java.io.IOException;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.mercury.backend.external.openai.ModerationClient;
import com.mercury.backend.external.openai.ModerationResult;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.dto.MeResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/*
 * [6.7 사진] API-ME-04 내 사진 올리기 흐름
 *   ① 회원 확인 → ② 크기(5MB) → ③ 진짜 jpg·png·webp인지 열어 보고 512 정사각형 jpg로 (ProfileImageProcessor)
 *   → ④ OpenAI Moderation (걸리면 400 IMAGE_REJECTED, 못 하면 502 EXTERNAL_API_ERROR, 둘 다 저장 안 함)
 *   → ⑤ 파일 저장 (ProfileImageStorage) → ⑥ DB에 주소 + 옛 사진 지우기 (MeService.applyPhoto, 트랜잭션)
 *
 * 왜 여기엔 @Transactional이 없나: ④ Moderation은 몇 초 걸릴 수 있어요. 그동안 DB 연결을 잡고 있지 않게
 *   트랜잭션은 ⑥ 짧은 부분(MeService)에만 둬요 (6.6 ReadingLogService + ReadingLogWriter와 같은 나눔)
 * Moderation에는 ③에서 다듬은 사진(512 jpg)을 보내요: 실제로 저장·표시할 그 사진이고, 작아서 빨라요 [제안]
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProfileImageService {

    static final long MAX_BYTES = 5L * 1024 * 1024;   // 5MB (API v2 ME-04)
    static final String MIME = "image/jpeg";           // ③에서 늘 jpg로 바꾸니까

    private final MeService meService;
    private final ProfileImageProcessor processor;
    private final ProfileImageStorage storage;
    private final ModerationClient moderationClient;

    public MeResponse.Profile upload(Long memberId, MultipartFile file) {
        // ① 비로그인·탈퇴 → 401 (돈·시간이 드는 Moderation을 부르기 전에)
        meService.checkActive(memberId);

        // ② 파일이 없거나 비었거나 5MB 넘음 → 400 IMAGE_INVALID
        if (file == null || file.isEmpty() || file.getSize() > MAX_BYTES) {
            throw new BusinessException(ErrorCode.IMAGE_INVALID);
        }

        // ③ 열어 보고 다듬기 (사진이 아니면 여기서 IMAGE_INVALID)
        ProfileImageProcessor.Result image = processor.toSquareJpeg(readBytes(file));

        // ④ 검사. 이유(종류)는 화면에 안 보여 주고 로그에만 (11/13 B 동의)
        ModerationResult result = moderationClient.checkImage(image.jpeg(), MIME);
        if (result.flagged()) {
            log.info("프로필 사진 막힘: 회원 {} 종류 {}", memberId, result.flaggedCategories());
            throw new BusinessException(ErrorCode.IMAGE_REJECTED);
        }

        // ⑤ 저장 → ⑥ DB. ⑥이 실패하면 방금 저장한 파일은 쓸 데가 없으니 지움
        String url = storage.save(memberId, image.jpeg());
        try {
            return meService.applyPhoto(memberId, url);
        } catch (RuntimeException e) {
            storage.deleteQuietly(url);
            throw e;
        }
    }

    /* API-ME-05 내 사진 지우기 */
    public MeResponse.Profile remove(Long memberId) {
        return meService.removePhoto(memberId);
    }

    private static byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.IMAGE_INVALID);   // 올리다 끊김 등
        }
    }
}
