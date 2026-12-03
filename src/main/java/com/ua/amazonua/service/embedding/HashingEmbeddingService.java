package com.ua.amazonua.service.embedding;

import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * Навчальна ДЕТЕРМІНОВАНА реалізація {@link EmbeddingService} (заняття 2/4) — БЕЗ ML-моделі.
 *
 * ШАР: service/embedding. Ідея (bag-of-words hashing / «hashing trick»): кожне слово тексту
 * хешуємо у кілька координат вектора й додаємо туди вагу. Отриманий вектор НОРМАЛІЗУЄМО
 * (ділимо на довжину). Властивості, достатні, щоб показати механіку pgvector:
 *  - той самий текст → той самий вектор (детермінованість);
 *  - тексти зі СПІЛЬНИМИ словами дають БЛИЖЧІ вектори (менша відстань <->);
 *  - тексти без спільних слів — далі один від одного.
 *
 * Це НЕ справжня семантика (синонімів «гарнітура» ≈ «навушники» не розуміє) — для цього
 * потрібна реальна модель ембедингів. Але контракт {@link EmbeddingService} той самий, тож
 * її можна підмінити (напр. на Ollama), не змінюючи пошук. Див. README.
 */
@Service
public class HashingEmbeddingService implements EmbeddingService {

    private static final int DIM = 64;   // має збігатися з vector(64) у міграції 009

    @Override
    public int dimension() {
        return DIM;
    }

    @Override
    public float[] embed(String text) {
        float[] v = new float[DIM];
        if (text == null || text.isBlank()) {
            v[0] = 1f;                       // ненульовий вектор для порожнього тексту
            return v;
        }
        // розбиваємо на слова (літери/цифри), нижній регістр
        String[] words = text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{Nd}]+");
        for (String w : words) {
            if (w.isEmpty()) continue;
            int h = w.hashCode();
            // кожне слово впливає на 2 координати (щоб вектор був «насиченіший»)
            int i1 = Math.floorMod(h, DIM);
            int i2 = Math.floorMod(h * 31 + 7, DIM);
            v[i1] += 1f;
            v[i2] += 0.5f;
        }
        return normalize(v);
    }

    /** Нормалізація до одиничної довжини — щоб порівнювалися напрямки, а не масштаби тексту. */
    private static float[] normalize(float[] v) {
        double sum = 0;
        for (float x : v) sum += x * x;
        double len = Math.sqrt(sum);
        if (len == 0) { v[0] = 1f; return v; }
        for (int i = 0; i < v.length; i++) v[i] = (float) (v[i] / len);
        return v;
    }
}
