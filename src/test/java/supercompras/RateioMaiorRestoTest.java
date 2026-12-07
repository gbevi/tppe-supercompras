package supercompras;

import static org.junit.Assert.assertEquals;

import java.util.Map;

import org.junit.Test;

import java.util.LinkedHashMap;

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

    @Test
    public void desempataPeloMenorIdentificador() {
        // Arrange
        long totalCentavos = 100L;

        Map<String, Long> pesos = new LinkedHashMap<>();
        pesos.put("caio", 1L);
        pesos.put("bia", 1L);
        pesos.put("ana", 1L);

        // Act
        Map<String, Long> resultado =
                RateioMaiorResto.ratear(totalCentavos, pesos);

        // Assert
        assertEquals(
                Map.of(
                        "ana", 34L,
                        "bia", 33L,
                        "caio", 33L),
                resultado);
    }
}