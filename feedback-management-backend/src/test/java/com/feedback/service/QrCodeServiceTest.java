package com.feedback.service;

import com.feedback.exception.BadRequestException;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QrCodeServiceTest {

    private final QrCodeService qrCodeService = new QrCodeService();

    @Test
    void generatesPngQrCodeThatContainsThePublicUrl() throws Exception {
        String url = "https://feedback.example.com/feedback/AbCdEfGh12345678AbCdEfGh12345678";

        byte[] png = qrCodeService.generatePng(url, 320);

        assertThat(png.length).isGreaterThan(200);
        assertThat(png[0]).isEqualTo((byte) 0x89);
        assertThat(new String(png, 1, 3, StandardCharsets.US_ASCII)).isEqualTo("PNG");

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        assertThat(image).isNotNull();
        assertThat(image.getWidth()).isEqualTo(320);
        assertThat(image.getHeight()).isEqualTo(320);

        QRCodeReader reader = new QRCodeReader();
        BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(image)));
        assertThat(reader.decode(bitmap).getText()).isEqualTo(url);
    }

    @Test
    void clampsRequestedSizeToSupportedRange() throws Exception {
        BufferedImage small = ImageIO.read(new ByteArrayInputStream(qrCodeService.generatePng("https://example.com", 10)));
        BufferedImage large = ImageIO.read(new ByteArrayInputStream(qrCodeService.generatePng("https://example.com", 5000)));

        assertThat(small.getWidth()).isEqualTo(100);
        assertThat(large.getWidth()).isEqualTo(1000);
    }

    @Test
    void rejectsEmptyContent() {
        assertThatThrownBy(() -> qrCodeService.generatePng(" ", 320))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("must not be empty");
    }
}
