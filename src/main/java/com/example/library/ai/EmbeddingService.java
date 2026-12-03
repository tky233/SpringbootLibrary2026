package com.example.library.ai;

import com.example.library.config.AiProperties;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * 文本向量化入口
 *
 * 优先使用大模型向量接口（语义理解更准确）；接口不可用时自动降级为
 * 本地哈希向量（TextVectorizer），两者用不同的 space 标识，互不混用。
 */
@Service
public class EmbeddingService {

    private final AiClient aiClient;
    private final AiProperties properties;

    public EmbeddingService(AiClient aiClient, AiProperties properties) {
        this.aiClient = aiClient;
        this.properties = properties;
    }

    /** 一次向量化结果：空间标识 + 向量 + 是否来自远程模型 */
    public record Embedded(String space, double[] vector, boolean remote) {
    }

    public Embedded embed(String text) {
        if (aiClient.remoteReady() && text != null && !text.isBlank()) {
            Optional<double[]> remoteVector = aiClient.embed(text);
            if (remoteVector.isPresent() && remoteVector.get().length >= 8) {
                double[] vector = remoteVector.get();
                return new Embedded(remoteSpace(vector.length), vector, true);
            }
        }
        return new Embedded(TextVectorizer.LOCAL_SPACE, TextVectorizer.embed(text), false);
    }

    /** 远程向量空间标识（换模型或换维度会自动失效重算） */
    public String remoteSpace(int dimension) {
        return "remote:" + properties.getEmbeddingModel() + ":" + dimension;
    }

    /** 当前期望的向量空间（仅用于展示与判断是否过期） */
    public String expectedSpace() {
        if (aiClient.remoteEnabled()) {
            return remoteSpace(properties.getEmbeddingDim() > 0 ? properties.getEmbeddingDim() : 0);
        }
        return TextVectorizer.LOCAL_SPACE;
    }

    public boolean remoteAvailable() {
        return aiClient.remoteReady();
    }

    public String localSpace() {
        return TextVectorizer.LOCAL_SPACE;
    }

    /**
     * 计算查询向量与已存向量的相似度。
     *
     * 若两段向量空间一致（同一模型、同一维度）直接算余弦；
     * 否则（换模型、历史数据、远程不可用）统一退化为本地向量空间计算，
     * 保证任何时候都能给出可比较的语义相似度。
     */
    public double similarity(double[] queryVector, String querySpace,
                             VectorCodec.Decoded stored, String storedText, double[] localQueryVector) {
        if (stored != null && stored.space().equals(querySpace) && stored.vector().length == queryVector.length) {
            return TextVectorizer.cosine(queryVector, stored.vector());
        }
        return TextVectorizer.cosine(localQueryVector, TextVectorizer.embed(storedText));
    }
}