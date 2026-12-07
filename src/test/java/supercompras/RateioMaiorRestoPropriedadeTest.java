package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import org.junit.Test;

public class RateioMaiorRestoPropriedadeTest {

    @Test
    public void conservaCentavosEmDiversosCenarios() {
        Random random = new Random(42L);

        for (int cenario = 0; cenario < 1000; cenario++) {
            // Arrange
            int quantidadeCompradores =
                    1 + random.nextInt(100);

            BigInteger totalCentavos =
                    new BigInteger(128, random);

            Map<String, BigInteger> pesos = new HashMap<>();

            for (int i = 0; i < quantidadeCompradores; i++) {
                pesos.put(
                        "comprador" + i,
                        new BigInteger(64, random)
                                .add(BigInteger.ONE));
            }

            // Act
            Map<String, BigInteger> resultado =
                    RateioMaiorResto.ratear(totalCentavos, pesos);

            // Assert
            BigInteger somaParcelas = BigInteger.ZERO;

            assertEquals(pesos.keySet(), resultado.keySet());

            for (BigInteger parcela : resultado.values()) {
                assertTrue(
                        "Parcela negativa no cenario " + cenario,
                        parcela.signum() >= 0);

                somaParcelas = somaParcelas.add(parcela);
            }

            assertEquals(
                    "Centavos nao conservados no cenario " + cenario,
                    totalCentavos,
                    somaParcelas);
        }
    }
}