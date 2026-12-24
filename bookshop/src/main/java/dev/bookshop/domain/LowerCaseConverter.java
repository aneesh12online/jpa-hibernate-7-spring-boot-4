package dev.bookshop.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Stores e-mail addresses in lower case so that the unique index is case-insensitive in practice. */
@Converter
public class LowerCaseConverter implements AttributeConverter<String, String> {

    @Override
    public String convertToDatabaseColumn(String attribute) {
        return attribute == null ? null : attribute.toLowerCase();
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        return dbData;
    }
}
