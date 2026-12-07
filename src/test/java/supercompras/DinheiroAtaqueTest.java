package supercompras;

import static org.junit.Assert.assertEquals;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

/**
 * Frente D, issue #19: ataca a precisão e a escala do dinheiro pelo fluxo público.
 * BigDecimal preserva os decimais e BigInteger evita overflow no rateio em centavos.
 * São defesas por tipos numéricos; o custo cresce com a quantidade de dígitos.
 */
public class DinheiroAtaqueTest {

    private MercadoFake mercado;
    private RepositorioEmMemoria repositorio;
    private SistemaCompras sistema;

    @Before
    public void configurarCenario() {
        mercado = new MercadoFake("Mercado A").frete("0.00").protocolo("P-1");
        repositorio = new RepositorioEmMemoria();
        sistema = new SistemaCompras(List.of(mercado), repositorio);
    }

    @Test
    public void expoeTodosOsValoresMonetariosComEscalaDoisAposRateio() {
        mercado.preco("LEI-0001", "0.125").frete("0.01");
        sistema.receberLista("ana", Map.of("LEI-0001", 1));
        sistema.receberLista("bia", Map.of("LEI-0001", 1));
        sistema.receberLista("caio", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        // A linha de 0.375 vira 0.38; o centavo do frete fica com ana.
        assertEquals(new BigDecimal("0.39"), resultado.getTotalLote());
        assertEquals(3, resultado.getPedidos().size());
        conferirPedido(resultado.getPedidos().get(0), "ana", "0.13", "0.01", "0.14");
        conferirPedido(resultado.getPedidos().get(1), "bia", "0.13", "0.00", "0.13");
        conferirPedido(resultado.getPedidos().get(2), "caio", "0.12", "0.00", "0.12");
        assertEquals(resultado.getPedidos(), repositorio.salvos());
    }

    @Test
    public void valoresInteirosEZerosMantemDuasCasasDecimais() {
        mercado.preco("LEI-0001", "1").frete("0");
        sistema.receberLista("ana", Map.of("LEI-0001", 2));

        ResultadoRodada resultado = sistema.fecharRodada();

        // Mesmo recebendo valores sem casas decimais, a saída deve ter escala 2.
        assertEquals(new BigDecimal("2.00"), resultado.getTotalLote());
        conferirPedido(resultado.getPedidos().get(0), "ana", "2.00", "0.00", "2.00");
    }

    @Test
    public void quantidade999ComPrecoAltoNaoEstouraCentavosNoTotalENoRateio() {
        mercado.preco("LEI-0001", "100000000000000.01");
        sistema.receberLista("ana", Map.of("LEI-0001", 999));
        sistema.receberLista("bia", Map.of("LEI-0001", 999));

        ResultadoRodada resultado = sistema.fecharRodada();

        // Até a parcela de um comprador ultrapassa o limite de long em centavos.
        assertEquals(new BigDecimal("199800000000000019.98"), resultado.getTotalLote());
        assertEquals(2, resultado.getPedidos().size());
        conferirPedido(resultado.getPedidos().get(0), "ana",
                "99900000000000009.99", "0.00", "99900000000000009.99");
        conferirPedido(resultado.getPedidos().get(1), "bia",
                "99900000000000009.99", "0.00", "99900000000000009.99");
        // Usa o repositório em memória; não testa a capacidade da coluna JDBC.
        assertEquals(resultado.getPedidos(), repositorio.salvos());
        assertEquals(1, mercado.chamadasComprar());
    }

    @Test
    public void precoComVinteCasasPreservaDigitosQueDecidemOArredondamento() {
        mercado.preco("LEI-0001", "0.12500000000000000001");
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        // Está acima de 0.125: converter para double apagaria o último dígito.
        assertEquals(new BigDecimal("0.13"), resultado.getTotalLote());
        conferirPedido(resultado.getPedidos().get(0), "ana", "0.13", "0.00", "0.13");
        // O preço unitário enviado ao mercado mantém todas as casas originais.
        assertEquals(new BigDecimal("0.12500000000000000001"),
                mercado.precosRecebidosNaCompra().get("LEI-0001"));
    }

    @Test
    public void precisaoDecimalImpedeEmpateFalsoNaEscolhaDoVencedor() {
        MercadoFake mercadoA = new MercadoFake("A")
                .preco("LEI-0001", "0.12500000000000000001").frete("0.00");
        MercadoFake mercadoZ = new MercadoFake("Z")
                .preco("LEI-0001", "0.12499999999999999999").frete("0.00");
        sistema = new SistemaCompras(List.of(mercadoA, mercadoZ), repositorio);
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        // Os preços viram 0.13 e 0.12; usar double criaria um empate em 0.125.
        assertEquals("Z", resultado.getMercadoVencedor());
        assertEquals(new BigDecimal("0.12"), resultado.getTotalLote());
        conferirPedido(resultado.getPedidos().get(0), "ana", "0.12", "0.00", "0.12");
        assertEquals(0, mercadoA.chamadasComprar());
        assertEquals(1, mercadoZ.chamadasComprar());
    }

    private static void conferirPedido(Pedido pedido, String comprador,
            String subtotal, String frete, String total) {
        assertEquals(comprador, pedido.getCompradorId());
        // equals de BigDecimal confere o valor e a escala, inclusive no zero.
        assertEquals(Map.of("LEI-0001", new BigDecimal(subtotal)), pedido.getValoresPorSku());
        assertEquals(new BigDecimal(subtotal), pedido.getSubtotal());
        assertEquals(new BigDecimal(frete), pedido.getFrete());
        assertEquals(new BigDecimal(total), pedido.getTotal());
    }
}
