package com.ua.amazonua.service.embedding;

/**
 * Перетворює текст на ембединг — числовий вектор фіксованої довжини (заняття 2/4).
 *
 * ШАР: service/embedding (абстракція). pgvector лише ЗБЕРІГАЄ й ПОРІВНЮЄ вектори, а САМ
 * вектор має дати застосунок. У реальних системах це робить ML-модель (локальна або через
 * API). Тут реалізація навчальна (детермінована), але контракт той самий — тож модель можна
 * підмінити, не змінюючи решту коду (DIP). Див. README, розділ «справжня модель через Ollama».
 */
public interface EmbeddingService {

    /** Розмірність вектора (має збігатися з типом стовпця vector(N) у БД). */
    int dimension();

    /** Вектор-ембединг тексту: однаковий текст → однаковий вектор; схожі тексти → ближчі вектори. */
    float[] embed(String text);

    /**
     * Представлення вектора у форматі літералу pgvector: "[0.12,-0.3,...]".
     * Саме такий рядок передають у нативний запит і кастять до типу vector.
     */
    default String toVectorLiteral(float[] v) {
        StringBuilder sb = new StringBuilder(v.length * 8).append('[');
        for (int i = 0; i < v.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(v[i]);
        }
        return sb.append(']').toString();
    }
}
