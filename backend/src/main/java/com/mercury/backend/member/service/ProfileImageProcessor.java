package com.mercury.backend.member.service;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

import org.springframework.stereotype.Component;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

/*
 * [6.7] 프로필 사진 다듬기 (API-ME-04 "정사각형으로 줄여 저장")
 * 받은 파일(jpg·png·webp) → 진짜 사진인지 열어 봄 → 가운데를 정사각형으로 자름 → 512×512로 줄임 → jpg로
 *
 * 왜 다시 만들어 저장하나 (받은 파일을 그대로 저장하지 않고)
 *   ① 크기가 일정해져서 화면이 빨라요 (5MB → 보통 50KB 안팎)
 *   ② 휴대폰 사진 안의 촬영 위치(GPS) 같은 정보(EXIF)가 새 파일에는 안 따라가요 (개인정보)
 *   ③ 이름만 .jpg인 다른 파일(실행 파일 등)은 여기서 열리지 않아 걸러져요
 * 왜 jpg로 저장하나: 자바 기본으로 쓸 수 있는 형식이 jpg·png. 사진은 jpg가 훨씬 작아요 [제안]
 *   (webp는 읽기만 더했어요: pom.xml imageio-webp. webp로 쓰려면 다른 프로그램이 필요해요)
 */
@Component
public class ProfileImageProcessor {

    public static final int SIZE = 512;                               // 저장할 한 변 길이(px) [제안]
    static final int MAX_SIDE = 8000;                                 // 이보다 크면 거절 (메모리 보호) [제안]
    static final Set<String> FORMATS = Set.of("jpeg", "png", "webp"); // 받는 형식 (API v2 ME-04)
    private static final float JPEG_QUALITY = 0.85f;                  // 0~1, 높을수록 선명·큼 [제안]

    /* 다듬은 결과: 저장할 jpg 바이트 + 원래 형식(로그용) */
    public record Result(byte[] jpeg, String sourceFormat) {
    }

    /*
     * 받은 바이트 → 512×512 jpg
     * jpg·png·webp가 아니거나, 열리지 않거나, 너무 크면 400 IMAGE_INVALID
     */
    public Result toSquareJpeg(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw invalid();
        }
        BufferedImage source;
        String format;
        // try-with-resources: 괄호 안에서 연 것을 끝날 때 자동으로 닫아 줌
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);   // 파일 앞부분을 보고 "이건 png" 등을 알아냄
            if (!readers.hasNext()) {
                throw invalid();                                           // 사진이 아님
            }
            ImageReader reader = readers.next();
            try {
                format = reader.getFormatName().toLowerCase(Locale.ROOT);  // "jpeg", "png", "webp", "gif" ...
                if (!FORMATS.contains(format)) {
                    throw invalid();                                       // gif·bmp 등은 안 받음
                }
                reader.setInput(in);
                // 다 읽기 전에 가로·세로만 먼저 봄: 50000×50000 같은 사진을 다 읽으면 메모리가 터져요
                if (reader.getWidth(0) > MAX_SIDE || reader.getHeight(0) > MAX_SIDE) {
                    throw invalid();
                }
                source = reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof BusinessException be) {
                throw be;
            }
            throw invalid();                                               // 깨진 파일 등
        }
        return new Result(writeJpeg(squareAndResize(source)), format);
    }

    /* 가운데 정사각형으로 잘라서 SIZE×SIZE로. 투명한 곳(png)은 흰색으로 채움 (jpg는 투명이 없어서) */
    static BufferedImage squareAndResize(BufferedImage source) {
        int side = Math.min(source.getWidth(), source.getHeight());   // 짧은 쪽 길이
        int x = (source.getWidth() - side) / 2;                        // 가운데에서 자르기 시작할 곳
        int y = (source.getHeight() - side) / 2;

        BufferedImage target = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = target.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR); // 부드럽게 줄이기
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, SIZE, SIZE);
            // 원본의 (x, y)~(x+side, y+side) 부분을 새 그림의 (0,0)~(SIZE,SIZE)에 맞춰 그림
            g.drawImage(source, 0, 0, SIZE, SIZE, x, y, x + side, y + side, null);
        } finally {
            g.dispose();
        }
        return target;
    }

    /* 그림 → jpg 바이트 (품질 0.85) */
    static byte[] writeJpeg(BufferedImage image) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(ios);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(JPEG_QUALITY);
            writer.write(null, new IIOImage(image, null, null), param);
        } catch (IOException e) {
            throw new IllegalStateException("jpg로 바꾸기 실패", e);   // 메모리 안에서라 거의 안 일어남 → 500
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    private static BusinessException invalid() {
        return new BusinessException(ErrorCode.IMAGE_INVALID);
    }
}
