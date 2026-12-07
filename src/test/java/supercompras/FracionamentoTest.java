package supercompras;

import static org.junit.Assert.assertEquals;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class FracionamentoTest {

    @Test
    public void conservaCentavosDaLinhaDoLote() {
        // Arrange
        MercadoFake mercado = new MercadoFake("A")
                .preco("LEI-0001", "0.125")
                .frete("0.00")
                .protocolo("P-A");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercado),
                new RepositorioEmMemoria());

        sistema.receberLista("ana", Map.of("LEI-0001", 1));
        sistema.receberLista("bia", Map.of("LEI-0001", 1));
        sistema.receberLista("caio", Map.of("LEI-0001", 1));

        // Act
        ResultadoRodada resultado = sistema.fecharRodada();

        // Assert
        BigDecimal soma = BigDecimal.ZERO;

        for (Pedido pedido : resultado.getPedidos()) {
            soma = soma.add(
                    pedido.getValoresPorSku().get("LEI-0001"));
        }

        assertEquals(new BigDecimal("0.38"), soma);
    }

    @Test
    public void distribuiFreteProporcionalmenteAoSubtotal() {
        MercadoFake mercado = new MercadoFake("A")
                .preco("LEI-0001", "10.00")
                .frete("30.00")
                .protocolo("P-A");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercado),
                new RepositorioEmMemoria());

        sistema.receberLista("ana", Map.of("LEI-0001", 1));
        sistema.receberLista("bia", Map.of("LEI-0001", 2));
        sistema.receberLista("caio", Map.of("LEI-0001", 3));

        ResultadoRodada resultado = sistema.fecharRodada();

        Map<String, BigDecimal> fretesEsperados = Map.of(
                "ana", new BigDecimal("5.00"),
                "bia", new BigDecimal("10.00"),
                "caio", new BigDecimal("15.00"));

        for (Pedido pedido : resultado.getPedidos()) {
            assertEquals(
                    fretesEsperados.get(pedido.getCompradorId()),
                    pedido.getFrete());
        }
    }

    @Test
    public void conservaTotalDosPedidosComFreteFracionado() {
        MercadoFake mercado = new MercadoFake("A")
                .preco("LEI-0001", "1.00")
                .frete("0.10")
                .protocolo("P-A");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercado),
                new RepositorioEmMemoria());

        sistema.receberLista("ana", Map.of("LEI-0001", 1));
        sistema.receberLista("bia", Map.of("LEI-0001", 1));
        sistema.receberLista("caio", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        BigDecimal soma = BigDecimal.ZERO;

        for (Pedido pedido : resultado.getPedidos()) {
            soma = soma.add(pedido.getTotal());
        }

        assertEquals(new BigDecimal("3.10"), soma);
        assertEquals(new BigDecimal("3.10"), resultado.getTotalLote());
    }

    @Test
    public void devolvePedidosOrdenadosPorIdentificadorDoComprador() {
        MercadoFake mercado = new MercadoFake("A")
                .preco("LEI-0001", "10.00")
                .frete("0.00")
                .protocolo("P-A");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercado),
                new RepositorioEmMemoria());

        sistema.receberLista("caio", Map.of("LEI-0001", 1));
        sistema.receberLista("bia", Map.of("LEI-0001", 1));
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        List<String> compradores = resultado.getPedidos()
                .stream()
                .map(Pedido::getCompradorId)
                .toList();

        assertEquals(
                List.of("ana", "bia", "caio"),
                compradores);
    }

    @Test
    public void compradorUnicoRecebeTodoValorDoLote() {
        MercadoFake mercado = new MercadoFake("A")
                .preco("LEI-0001", "0.125")
                .frete("2.50")
                .protocolo("P-A");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercado),
                new RepositorioEmMemoria());

        sistema.receberLista("ana", Map.of("LEI-0001", 3));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(1, resultado.getPedidos().size());

        Pedido pedido = resultado.getPedidos().get(0);

        assertEquals("P-A-ana", pedido.getId());
        assertEquals(new BigDecimal("0.38"),
                pedido.getValoresPorSku().get("LEI-0001"));
        assertEquals(new BigDecimal("0.38"), pedido.getSubtotal());
        assertEquals(new BigDecimal("2.50"), pedido.getFrete());
        assertEquals(new BigDecimal("2.88"), pedido.getTotal());
        assertEquals(new BigDecimal("2.88"), resultado.getTotalLote());
    }

    @Test
    public void freteZeroMantemSubtotaisETotaisIguais() {
        MercadoFake mercado = new MercadoFake("A")
                .preco("LEI-0001", "10.00")
                .frete("0.00")
                .protocolo("P-A");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercado),
                new RepositorioEmMemoria());

        sistema.receberLista("ana", Map.of("LEI-0001", 1));
        sistema.receberLista("bia", Map.of("LEI-0001", 2));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(2, resultado.getPedidos().size());

        for (Pedido pedido : resultado.getPedidos()) {
            assertEquals(new BigDecimal("0.00"), pedido.getFrete());
            assertEquals(pedido.getSubtotal(), pedido.getTotal());
        }

        assertEquals(new BigDecimal("30.00"), resultado.getTotalLote());
    }

    @Test
    public void conservaCentavosDeCadaSkuIndependentemente() {
        MercadoFake mercado = new MercadoFake("A")
                .preco("LEI-0001", "0.125")
                .preco("CAF-0003", "0.333")
                .frete("0.00")
                .protocolo("P-A");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercado),
                new RepositorioEmMemoria());

        sistema.receberLista("ana", Map.of(
                "LEI-0001", 1,
                "CAF-0003", 2));

        sistema.receberLista("bia", Map.of(
                "LEI-0001", 2,
                "CAF-0003", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        Pedido ana = resultado.getPedidos().get(0);
        Pedido bia = resultado.getPedidos().get(1);

        assertEquals(new BigDecimal("0.13"),
                ana.getValoresPorSku().get("LEI-0001"));
        assertEquals(new BigDecimal("0.25"),
                bia.getValoresPorSku().get("LEI-0001"));

        assertEquals(new BigDecimal("0.67"),
                ana.getValoresPorSku().get("CAF-0003"));
        assertEquals(new BigDecimal("0.33"),
                bia.getValoresPorSku().get("CAF-0003"));

        assertEquals(new BigDecimal("0.80"), ana.getSubtotal());
        assertEquals(new BigDecimal("0.58"), bia.getSubtotal());

        assertEquals(new BigDecimal("1.38"), resultado.getTotalLote());
    }

    @Test
    public void linhaRateadaEhExatamenteALinhaQueFormaOTotalDoLote() {
        MercadoFake mercado = new MercadoFake("A")
                .preco("LEI-0001", "0.077")
                .frete("0.125")
                .protocolo("P-A");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercado),
                new RepositorioEmMemoria());

        sistema.receberLista("ana", Map.of("LEI-0001", 2));
        sistema.receberLista("bia", Map.of("LEI-0001", 3));

        ResultadoRodada resultado = sistema.fecharRodada();

        BigDecimal somaDaLinha = BigDecimal.ZERO;
        BigDecimal somaDosFretes = BigDecimal.ZERO;
        BigDecimal somaDosTotais = BigDecimal.ZERO;

        for (Pedido pedido : resultado.getPedidos()) {
            somaDaLinha = somaDaLinha.add(
                    pedido.getValoresPorSku().get("LEI-0001"));
            somaDosFretes = somaDosFretes.add(pedido.getFrete());
            somaDosTotais = somaDosTotais.add(pedido.getTotal());
        }

        assertEquals(new BigDecimal("0.38"), somaDaLinha);
        assertEquals(new BigDecimal("0.12"), somaDosFretes);
        assertEquals(new BigDecimal("0.50"), resultado.getTotalLote());
        assertEquals(resultado.getTotalLote(), somaDosTotais);
    }
}