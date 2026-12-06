package supercompras;

import static org.junit.Assert.assertEquals;

import java.util.Map;

import org.junit.Test;

public class RateioMaiorRestoTest {

    @Test
    public void reproduzExemploDoApendice() {
        // Arrange
        long totalCentavos = 1000L;

        Map<String, Long> pesos = Map.of(
                "ana", 1L,
                "bia", 2L,
                "caio", 4L);

        // Act
        Map<String, Long> resultado =
                RateioMaiorResto.ratear(totalCentavos, pesos);

        // Assert
        assertEquals(
                Map.of(
                        "ana", 143L,
                        "bia", 286L,
                        "caio", 571L),
                resultado);
    }
}