package supercompras;

import static org.junit.Assert.assertEquals;

import java.util.Map;

import org.junit.Test;

import java.math.BigDecimal;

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

    @Test
    public void rateiaSkuComValorSuperiorAoLimiteDeLong() {
        // Arrange
        BigDecimal valorDaLinha =
                new BigDecimal("200000000000000000.00");

        Map<String, Long> quantidades = Map.of(
                "ana", 1L,
                "bia", 1L);

        // Act
        Map<String, BigDecimal> resultado =
                Rateio.ratearSku(valorDaLinha, quantidades);

        // Assert
        BigDecimal metade = new BigDecimal("100000000000000000.00");

        assertEquals(
                Map.of(
                        "ana", metade,
                        "bia", metade),
                resultado);
    }

    @Test
    public void rateiaFreteComSubtotaisSuperioresAoLimiteDeLong() {
        // Arrange
        BigDecimal frete = new BigDecimal("10.00");

        Map<String, BigDecimal> subtotais = Map.of(
                "ana", new BigDecimal("100000000000000000.00"),
                "bia", new BigDecimal("300000000000000000.00"));

        // Act
        Map<String, BigDecimal> resultado =
                Rateio.ratearFrete(frete, subtotais);

        // Assert
        assertEquals(
                Map.of(
                        "ana", new BigDecimal("2.50"),
                        "bia", new BigDecimal("7.50")),
                resultado);
    }
}