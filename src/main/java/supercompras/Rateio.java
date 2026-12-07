package supercompras;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;

final class Rateio {

    private static final int CASAS_DE_CENTAVOS = 2;

    private Rateio() {
    }

    static Map<String, BigDecimal> ratearSku(
            BigDecimal valorDaLinha,
            Map<String, Long> quantidades) {

        Map<String, BigInteger> pesos = new HashMap<>();

        for (var entrada : quantidades.entrySet()) {
            pesos.put(
                    entrada.getKey(),
                    BigInteger.valueOf(entrada.getValue()));
        }

        return emReais(
                RateioMaiorResto.ratear(emCentavos(valorDaLinha), pesos));
    }

    static Map<String, BigDecimal> ratearFrete(
            BigDecimal freteDoLote,
            Map<String, BigDecimal> subtotais) {

        Map<String, BigInteger> pesos = new HashMap<>();

        for (var entrada : subtotais.entrySet()) {
            pesos.put(
                    entrada.getKey(),
                    emCentavos(entrada.getValue()));
        }

        return emReais(
                RateioMaiorResto.ratear(emCentavos(freteDoLote), pesos));
    }

    private static BigInteger emCentavos(BigDecimal valorEmReais) {
        assert valorEmReais.scale() == CASAS_DE_CENTAVOS
                : "valor monetário deve chegar ao rateio já arredondado pelo Cotador (RN-05)";

        return valorEmReais
                .movePointRight(CASAS_DE_CENTAVOS)
                .toBigIntegerExact();
    }

    private static Map<String, BigDecimal> emReais(
            Map<String, BigInteger> parcelasEmCentavos) {

        Map<String, BigDecimal> valores = new HashMap<>();

        for (var parcela : parcelasEmCentavos.entrySet()) {
            valores.put(
                    parcela.getKey(),
                    new BigDecimal(parcela.getValue(), CASAS_DE_CENTAVOS));
        }

        return valores;
    }
}
