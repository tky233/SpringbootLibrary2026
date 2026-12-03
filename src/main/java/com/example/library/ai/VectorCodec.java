package com.example.library.ai;

import java.util.Locale;

/**
 * 向量编解码：数据库 embedding 列存文本
 *
 * 格式：{space}|{v1},{v2},{v3}...
 * 其中 space 标明向量由哪个模型（或本地算法）生成，
 * 换模型后维度/空间不一致时能够识别并重新计算，避免「拿 1536 维和 1024 维对比」的错误。
 */
public final class VectorCodec {

    private VectorCodec() {
    }

    public record Decoded(String space, double[] vector) {
    }

    public static String encode(String space, double[] vector) {
        if (space == null || vector == null || vector.length == 0) {
            return null;
        }
        StringBuilder builder = new StringBuilder(space.length() + vector.length * 10);
        builder.append(space).append('|');
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(String.format(Locale.ROOT, "%.5f", vector[i]));
        }
        return builder.toString();
    }

    public static Decoded decode(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        int split = text.indexOf('|');
        if (split <= 0 || split == text.length() - 1) {
            // 兼容历史数据：只有逗号分隔的数字，视为未知空间
            return decodeLegacy(text);
        }
        String space = text.substring(0, split);
        String body = text.substring(split + 1);
        String[] parts = body.split(",");
        double[] vector = new double[parts.length];
        try {
            for (int i = 0; i < parts.length; i++) {
                vector[i] = Double.parseDouble(parts[i].trim());
            }
        } catch (NumberFormatException e) {
            return null;
        }
        return new Decoded(space, vector);
    }

    private static Decoded decodeLegacy(String text) {
        String[] parts = text.split(",");
        if (parts.length < 8) {
            return null;
        }
        double[] vector = new double[parts.length];
        try {
            for (int i = 0; i < parts.length; i++) {
                vector[i] = Double.parseDouble(parts[i].trim());
            }
        } catch (NumberFormatException e) {
            return null;
        }
        return new Decoded("legacy:" + parts.length, vector);
    }
}