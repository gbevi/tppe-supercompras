package supercompras;

import java.math.BigDecimal;

import java.math.RoundingMode;
import java.util.Map;
import java.util.HashMap;

final class Rateio {

    private Rateio() {
    }

    static Map<String, BigDecimal> ratearSku(
            BigDecimal precoUnitario,
            Map<String, Long> quantidades) {

        long quantidadeTotal = 0;

        for (long quantidade : quantidades.values()) {
            quantidadeTotal += quantidade;
        }

        BigDecimal valorLinha = precoUnitario
                .multiply(BigDecimal.valueOf(quantidadeTotal))
                .setScale(2, RoundingMode.HALF_EVEN);

        long totalCentavos = valorLinha
                .movePointRight(2)
                .longValueExact();

        Map<String, Long> parcelas =
                RateioMaiorResto.ratear(totalCentavos, quantidades);

        Map<String, BigDecimal> valores = new HashMap<>();

        for (String comprador : parcelas.keySet()) {
            valores.put(
                    comprador,
                    BigDecimal.valueOf(parcelas.get(comprador), 2));
        }

        return valores;
    }

    static Map<String, BigDecimal> ratearFrete(
            BigDecimal freteLote,
            Map<String, BigDecimal> subtotais) {

        Map<String, Long> pesos = new HashMap<>();

        for (var entrada : subtotais.entrySet()) {
            pesos.put(
                    entrada.getKey(),
                    entrada.getValue().movePointRight(2).longValueExact());
        }

        long totalCentavos = freteLote
                .setScale(2, RoundingMode.HALF_EVEN)
                .movePointRight(2)
                .longValueExact();

        Map<String, Long> parcelas =
                RateioMaiorResto.ratear(totalCentavos, pesos);

        Map<String, BigDecimal> valores = new HashMap<>();

        for (var parcela : parcelas.entrySet()) {
            valores.put(
                    parcela.getKey(),
                    BigDecimal.valueOf(parcela.getValue(), 2));
        }

        return valores;
    }
}