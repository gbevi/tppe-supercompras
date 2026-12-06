package supercompras;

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

        long somaPesos = 0;

        for (long peso : pesos.values()) {
            somaPesos += peso;
        }

        Map<String, Long> parcelas = new HashMap<>();
        Map<String, Long> restos = new HashMap<>();

        long totalDistribuido = 0;

        for (String comprador : pesos.keySet()) {
            long numerador = totalCentavos * pesos.get(comprador);

            long parcela = numerador / somaPesos;
            long resto = numerador % somaPesos;

            parcelas.put(comprador, parcela);
            restos.put(comprador, resto);

            totalDistribuido += parcela;
        }

        long centavosRestantes = totalCentavos - totalDistribuido;

        List<String> compradores = new ArrayList<>(pesos.keySet());

        compradores.sort((a, b) -> {
            int comparacao = Long.compare(restos.get(b), restos.get(a));

            if (comparacao != 0) {
                return comparacao;
            }

            return a.compareTo(b);
        });

        for (int i = 0; i < centavosRestantes; i++) {
            String comprador = compradores.get(i);

            parcelas.put(comprador, parcelas.get(comprador) + 1);
        }

        return parcelas;
    }
}
