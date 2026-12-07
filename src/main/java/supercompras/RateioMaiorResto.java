package supercompras;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class RateioMaiorResto {

    private RateioMaiorResto() {
    }

    static Map<String, Long> ratear(
            long totalCentavos,
            Map<String, Long> pesos) {

        Map<String, BigInteger> pesosExatos = new HashMap<>();

        for (var entrada : pesos.entrySet()) {
            pesosExatos.put(
                    entrada.getKey(),
                    BigInteger.valueOf(entrada.getValue()));
        }

        Map<String, BigInteger> parcelas =
                ratear(BigInteger.valueOf(totalCentavos), pesosExatos);

        Map<String, Long> resultado = new HashMap<>();

        for (var parcela : parcelas.entrySet()) {
            resultado.put(
                    parcela.getKey(),
                    parcela.getValue().longValueExact());
        }

        return resultado;
    }

    static Map<String, BigInteger> ratear(
            BigInteger totalCentavos,
            Map<String, BigInteger> pesos) {

        BigInteger somaPesos = BigInteger.ZERO;

        for (BigInteger peso : pesos.values()) {
            somaPesos = somaPesos.add(peso);
        }

        assert somaPesos.signum() > 0
                : "a soma dos pesos do rateio deve ser positiva";

        Map<String, BigInteger> parcelas = new HashMap<>();
        Map<String, BigInteger> restos = new HashMap<>();

        BigInteger totalDistribuido = BigInteger.ZERO;

        for (String comprador : pesos.keySet()) {
            BigInteger numerador =
                    totalCentavos.multiply(pesos.get(comprador));

            BigInteger[] divisao =
                    numerador.divideAndRemainder(somaPesos);

            BigInteger parcela = divisao[0];
            BigInteger resto = divisao[1];

            parcelas.put(comprador, parcela);
            restos.put(comprador, resto);

            totalDistribuido = totalDistribuido.add(parcela);
        }

        int centavosRestantes = totalCentavos
                .subtract(totalDistribuido)
                .intValueExact();

        List<String> compradores =
                new ArrayList<>(pesos.keySet());

        compradores.sort((a, b) -> {
            int comparacao =
                    restos.get(b).compareTo(restos.get(a));

            if (comparacao != 0) {
                return comparacao;
            }

            return a.compareTo(b);
        });

        for (int i = 0; i < centavosRestantes; i++) {
            String comprador = compradores.get(i);

            parcelas.put(
                    comprador,
                    parcelas.get(comprador).add(BigInteger.ONE));
        }

        assert parcelas.values().stream()
            .reduce(BigInteger.ZERO, BigInteger::add)
            .equals(totalCentavos)
            : "O rateio deve conservar o total de centavos";

        return parcelas;
    }
}