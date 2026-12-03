package com.ua.amazonua.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Одна характеристика товару: назва + значення (напр. "Колір" → "Чорний").
 *
 * ШАР: domain. @Embeddable — вбудовуваний тип: не має власної таблиці/id, а зберігається
 * у складі колекції товару (@ElementCollection у {@link Book}) як рядки таблиці
 * book_characteristics. Колонку value названо char_value, бо VALUE — зарезервоване слово SQL.
 */
@Embeddable
public class Characteristic {

    @Column(name = "char_name")
    private String title;

    @Column(name = "char_value")
    private String value;

    public Characteristic() {
    }

    public Characteristic(String title, String value) {
        this.title = title;
        this.value = value;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getValue() {
        return value;
    }

    public void setValue(String value) {
        this.value = value;
    }
}
