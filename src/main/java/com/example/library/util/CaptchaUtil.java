package com.example.library.util;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.SecureRandom;

/**
 * 图片验证码工具：生成 4 位字符 + PNG 图片
 */
public final class CaptchaUtil {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final char[] CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();

    private CaptchaUtil() {
    }

    public static String randomCode(int length) {
        StringBuilder builder = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            builder.append(CHARS[RANDOM.nextInt(CHARS.length)]);
        }
        return builder.toString();
    }

    public static byte[] png(String code) throws IOException {
        int width = 124;
        int height = 42;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            // 渐变背景
            graphics.setPaint(new java.awt.GradientPaint(0, 0, new Color(238, 245, 255),
                    width, height, new Color(214, 231, 255)));
            graphics.fillRect(0, 0, width, height);

            // 干扰线
            graphics.setStroke(new BasicStroke(1.2f));
            for (int i = 0; i < 6; i++) {
                graphics.setColor(randomColor(150, 210));
                int x1 = RANDOM.nextInt(width);
                int y1 = RANDOM.nextInt(height);
                int x2 = RANDOM.nextInt(width);
                int y2 = RANDOM.nextInt(height);
                graphics.drawLine(x1, y1, x2, y2);
            }

            // 字符
            int step = width / (code.length() + 1);
            for (int i = 0; i < code.length(); i++) {
                AffineTransform original = graphics.getTransform();
                double angle = (RANDOM.nextDouble() - 0.5) * 0.5;
                int x = step * (i + 1) - 10;
                int y = height / 2 + 10;
                graphics.rotate(angle, x, y);
                graphics.setFont(new Font("Arial", Font.BOLD, 25 + RANDOM.nextInt(4)));
                graphics.setColor(randomColor(20, 110));
                graphics.drawString(String.valueOf(code.charAt(i)), x, y);
                graphics.setTransform(original);
            }

            // 噪点
            graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.55f));
            for (int i = 0; i < 60; i++) {
                graphics.setColor(randomColor(120, 220));
                int x = RANDOM.nextInt(width);
                int y = RANDOM.nextInt(height);
                graphics.fillOval(x, y, 2, 2);
            }
        } finally {
            graphics.dispose();
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }

    private static Color randomColor(int min, int max) {
        int range = max - min;
        return new Color(min + RANDOM.nextInt(range), min + RANDOM.nextInt(range), min + RANDOM.nextInt(range));
    }
}