package supercompras;

import static org.junit.Assert.assertEquals;

import java.util.Map;

import org.junit.Test;

public class RateioMaiorRestoAtaqueTest {

    @Test
    public void rateiaValoresGrandesSemOverflowNaMultiplicacao() {
        // Arrange
        long totalCentavos = Long.MAX_VALUE;

        Map<String, Long> pesos = Map.of(
                "ana", 2L,
                "bia", 1L);

        // Act
        Map<String, Long> resultado =
                RateioMaiorResto.ratear(totalCentavos, pesos);

        // Assert
        assertEquals(
                Map.of(
                        "ana", 6148914691236517205L,
                        "bia", 3074457345618258602L),
                resultado);
    }

    @Test
    public void rateiaSemOverflowNaSomaDosPesos() {
        // Arrange
        long totalCentavos = 1L;

        Map<String, Long> pesos = Map.of(
                "ana", Long.MAX_VALUE,
                "bia", Long.MAX_VALUE);

        // Act
        Map<String, Long> resultado =
                RateioMaiorResto.ratear(totalCentavos, pesos);

        // Assert
        assertEquals(
                Map.of(
                        "ana", 1L,
                        "bia", 0L),
                resultado);
    }
}