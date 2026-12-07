package supercompras;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;

final class Rateio {

    private Rateio() {
    }

    static Map<String, BigDecimal> ratearSku(
            BigDecimal precoUnitario,
            Map<String, Long> quantidades) {

        BigInteger quantidadeTotal = BigInteger.ZERO;

        Map<String, BigInteger> pesos = new HashMap<>();

        for (var entrada : quantidades.entrySet()) {
            BigInteger quantidade =
                    BigInteger.valueOf(entrada.getValue());

            quantidadeTotal = quantidadeTotal.add(quantidade);

            pesos.put(entrada.getKey(), quantidade);
        }

        BigDecimal valorLinha = precoUnitario
                .multiply(new BigDecimal(quantidadeTotal))
                .setScale(2, RoundingMode.HALF_EVEN);

        BigInteger totalCentavos = valorLinha
                .movePointRight(2)
                .toBigIntegerExact();

        Map<String, BigInteger> parcelas =
                RateioMaiorResto.ratear(totalCentavos, pesos);

        Map<String, BigDecimal> valores = new HashMap<>();

        for (var parcela : parcelas.entrySet()) {
            valores.put(
                    parcela.getKey(),
                    new BigDecimal(parcela.getValue(), 2));
        }

        return valores;
    }

    static Map<String, BigDecimal> ratearFrete(
            BigDecimal freteLote,
            Map<String, BigDecimal> subtotais) {

        Map<String, BigInteger> pesos = new HashMap<>();

        for (var entrada : subtotais.entrySet()) {
            pesos.put(
                    entrada.getKey(),
                    entrada.getValue()
                            .movePointRight(2)
                            .toBigIntegerExact());
        }

        BigInteger totalCentavos = freteLote
                .setScale(2, RoundingMode.HALF_EVEN)
                .movePointRight(2)
                .toBigIntegerExact();

        Map<String, BigInteger> parcelas =
                RateioMaiorResto.ratear(totalCentavos, pesos);

        Map<String, BigDecimal> valores = new HashMap<>();

        for (var parcela : parcelas.entrySet()) {
            valores.put(
                    parcela.getKey(),
                    new BigDecimal(parcela.getValue(), 2));
        }

        return valores;
    }
}