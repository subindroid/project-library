package com.mercury.backend.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import com.mercury.backend.global.exception.ErrorCode;

/*
 * [6.7] 사진 다듬기. 시험 사진은 테스트 안에서 만들어요 (webp만 파일: test/resources/images/sample_300x200.webp,
 * 왼쪽 1/3 빨강 · 가운데 1/3 파랑 · 오른쪽 1/3 빨강)
 */
class ProfileImageProcessorTest {

    private final ProfileImageProcessor processor = new ProfileImageProcessor();

    /* 가로 w × 세로 h, 전부 color인 사진을 format(png·jpg·gif)으로 */
    private static byte[] image(int w, int h, Color color, String format) throws IOException {
        int type = "png".equals(format) ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        BufferedImage img = new BufferedImage(w, h, type);
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                img.setRGB(x, y, color.getRGB());
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, format, out);
        return out.toByteArray();
    }

    private static BufferedImage read(byte[] jpeg) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(jpeg));
    }

    @Test
    void png는_512_정사각형_jpg가_된다() throws IOException {
        ProfileImageProcessor.Result r = processor.toSquareJpeg(image(800, 600, Color.GREEN, "png"));

        assertThat(r.sourceFormat()).isEqualTo("png");
        BufferedImage out = read(r.jpeg());
        assertThat(out.getWidth()).isEqualTo(512);
        assertThat(out.getHeight()).isEqualTo(512);
        // jpg 앞 두 바이트는 늘 FF D8
        assertThat(r.jpeg()[0]).isEqualTo((byte) 0xFF);
        assertThat(r.jpeg()[1]).isEqualTo((byte) 0xD8);
    }

    @Test
    void jpg도_받는다() throws IOException {
        assertThat(processor.toSquareJpeg(image(100, 300, Color.BLUE, "jpg")).sourceFormat()).isEqualTo("jpeg");
    }

    @Test
    void webp도_읽고_가운데를_자른다() throws IOException {
        byte[] webp;
        try (InputStream in = getClass().getResourceAsStream("/images/sample_300x200.webp")) {
            webp = in.readAllBytes();
        }
        ProfileImageProcessor.Result r = processor.toSquareJpeg(webp);
        assertThat(r.sourceFormat()).isEqualTo("webp");

        // 300×200의 가운데 200×200 = 빨강 50 + 파랑 100 + 빨강 50 → 512로 늘리면 가운데는 파랑, 양 끝은 빨강
        BufferedImage out = read(r.jpeg());
        Color center = new Color(out.getRGB(256, 256));
        Color left = new Color(out.getRGB(10, 256));
        assertThat(center.getBlue()).isGreaterThan(150);
        assertThat(left.getRed()).isGreaterThan(150);
    }

    @Test
    void 투명한_곳은_흰색으로() throws IOException {
        byte[] transparent = image(50, 50, new Color(0, 0, 0, 0), "png");   // 완전 투명
        Color c = new Color(read(processor.toSquareJpeg(transparent).jpeg()).getRGB(256, 256));
        assertThat(c.getRed()).isGreaterThan(240);
        assertThat(c.getGreen()).isGreaterThan(240);
    }

    @Test
    void gif는_안_받는다() throws IOException {
        byte[] gif = image(10, 10, Color.RED, "gif");
        assertThatThrownBy(() -> processor.toSquareJpeg(gif))
                .extracting("errorCode").isEqualTo(ErrorCode.IMAGE_INVALID);
    }

    @Test
    void 사진이_아니거나_비었으면_400() {
        assertThatThrownBy(() -> processor.toSquareJpeg("hello".getBytes(StandardCharsets.UTF_8)))
                .extracting("errorCode").isEqualTo(ErrorCode.IMAGE_INVALID);
        assertThatThrownBy(() -> processor.toSquareJpeg(new byte[0]))
                .extracting("errorCode").isEqualTo(ErrorCode.IMAGE_INVALID);
        assertThatThrownBy(() -> processor.toSquareJpeg(null))
                .extracting("errorCode").isEqualTo(ErrorCode.IMAGE_INVALID);
    }

    @Test
    void 앞부분만_png고_뒤가_깨졌으면_400() throws IOException {
        byte[] png = image(100, 100, Color.RED, "png");
        byte[] broken = java.util.Arrays.copyOf(png, 40);   // 앞 40바이트만 (머리는 있고 그림은 없음)
        assertThatThrownBy(() -> processor.toSquareJpeg(broken))
                .extracting("errorCode").isEqualTo(ErrorCode.IMAGE_INVALID);
    }

    @Test
    void 한_변이_8000보다_크면_400() throws IOException {
        byte[] wide = image(8001, 2, Color.RED, "png");
        assertThatThrownBy(() -> processor.toSquareJpeg(wide))
                .extracting("errorCode").isEqualTo(ErrorCode.IMAGE_INVALID);
    }
}
