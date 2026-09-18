package com.suxberger.erp.servidor.vendas.dominio;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.math.BigDecimal;

/** Persistência dos objetos de valor como colunas simples ({@code NUMERIC(12,2)} e {@code INT}). */
final class ConversoresDeValor {

    private ConversoresDeValor() {}

    @Converter(autoApply = true)
    static class DeDinheiro implements AttributeConverter<Dinheiro, BigDecimal> {
        @Override
        public BigDecimal convertToDatabaseColumn(Dinheiro dinheiro) {
            return dinheiro == null ? null : dinheiro.valor();
        }

        @Override
        public Dinheiro convertToEntityAttribute(BigDecimal valor) {
            return valor == null ? null : new Dinheiro(valor);
        }
    }

    @Converter(autoApply = true)
    static class DePeso implements AttributeConverter<Peso, Integer> {
        @Override
        public Integer convertToDatabaseColumn(Peso peso) {
            return peso == null ? null : peso.gramas();
        }

        @Override
        public Peso convertToEntityAttribute(Integer gramas) {
            return gramas == null ? null : new Peso(gramas);
        }
    }
}
